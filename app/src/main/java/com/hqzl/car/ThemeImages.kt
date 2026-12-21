package com.hqzl.car

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlin.coroutines.resume

private val themeImageHttp by lazy {
    okhttp3.OkHttpClient.Builder()
        .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(22, java.util.concurrent.TimeUnit.SECONDS)
        .build()
}

/** 默认主题使用包内图片，在线主题使用可恢复缓存。 */
internal data class ThemeImageState(val image: ImageBitmap?, val loading: Boolean)

@Composable
fun rememberThemeImage(kind: String, id: String): ImageBitmap? = rememberThemeImageState(kind, id).image

@Composable
internal fun rememberThemeImageState(kind: String, id: String): ThemeImageState {
    val ctx = LocalContext.current.applicationContext
    val assetVersion = if (id == DEFAULT_THEME_ID) null else HqThemeStore.themes.firstOrNull { it.id == id }?.assetVersion
    val plan = remember(kind, id, assetVersion) { planThemeImage(kind, id, assetVersion) }
        ?: return ThemeImageState(null, false)
    val edge = if (kind == "thumb") {
        with(LocalDensity.current) { 216.dp.roundToPx() }.coerceIn(216, 640)
    } else 1280
    val sourceKey = plan.source
    val generation = if (plan.bundled) 0 else HqThemeStore.imageRefresh
    val revision = plan.revision
    val key = "$revision/$edge/$generation"
    // Keep the old pixels visible until a valid replacement is ready.
    var bmp by remember(sourceKey, edge) { mutableStateOf(themeBitmapCache.get(key)) }
    var loading by remember(sourceKey, edge) { mutableStateOf(bmp == null) }
    LaunchedEffect(key) {
        loading = bmp == null
        val replacement = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            themeBitmapLocks[themeStripe(sourceKey)].withLock {
                themeBitmapCache.get(key) ?: themeBitmapBudget.withPermit {
                    val refresh = generation > 0 && themeRefreshed.get(revision) != generation
                    val loaded = loadThemeBitmap(ctx, plan, edge, refresh)
                    if (loaded?.current == true) {
                        themeBitmapCache.put(key, loaded.bitmap)
                        if (refresh) themeRefreshed.put(revision, generation)
                    }
                    loaded?.bitmap
                }
            }
        }
        if (replacement != null) bmp = replacement
        loading = false
    }
    return ThemeImageState(remember(bmp) { bmp?.asImageBitmap() }, loading)
}

private const val MAX_THEME_IMAGE_BYTES = 12L * 1024 * 1024
private val themeBitmapBudget = kotlinx.coroutines.sync.Semaphore(2)
private val themeDecodeBudget = java.util.concurrent.Semaphore(2)
private val themeBitmapLocks = Array(32) { kotlinx.coroutines.sync.Mutex() }
// Cancelled OkHttp callbacks can outlive their Compose coroutine briefly.
private val themePublishLocks = Array(32) { Any() }
private fun themeStripe(sourceKey: String): Int = (sourceKey.hashCode() and Int.MAX_VALUE) % themeBitmapLocks.size
private val themeRefreshed = android.util.LruCache<String, Int>(256)
private val themeBitmapCache = object : android.util.LruCache<String, Bitmap>(8 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
}
private data class LoadedThemeImage(val bitmap: Bitmap, val current: Boolean)

private fun decodeThemeBitmap(
    targetEdge: Int,
    active: () -> Boolean = { true },
    open: () -> java.io.InputStream,
): Bitmap? {
    themeDecodeBudget.acquire()
    try {
        if (!active()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || !active()) return null
        val factor = try {
            RustAppCore.imageSample(bounds.outWidth, bounds.outHeight, targetEdge)
        } catch (_: LinkageError) {
            // Fail safely instead of decoding potentially unbounded dimensions.
            return null
        }
        if (factor <= 0) return null
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inSampleSize = factor
        }
        return open().use { BitmapFactory.decodeStream(it, null, options) }
    } finally {
        themeDecodeBudget.release()
    }
}

private suspend fun loadThemeBitmap(
    ctx: android.content.Context,
    plan: ThemeImagePlan,
    edge: Int,
    refresh: Boolean,
): LoadedThemeImage? {
    return try {
        if (plan.bundled) {
            return decodeThemeBitmap(edge) { ctx.assets.open("themes/${plan.remote}") }
                ?.let { LoadedThemeImage(it, true) }
        }
        val dir = java.io.File(ctx.filesDir, "theme_cache").apply { mkdirs() }
        val file = java.io.File(dir, plan.filename)
        fun decodeFile(candidate: java.io.File): Bitmap? =
            if (candidate.isFile && candidate.length() in 1..MAX_THEME_IMAGE_BYTES) {
                runCatching { decodeThemeBitmap(edge) { candidate.inputStream() } }.getOrNull()
            } else null
        val existing = decodeFile(file)
        if (!refresh && existing != null) return LoadedThemeImage(existing, true)
        val req = okhttp3.Request.Builder()
            .url("$THEME_BASE_URL/${plan.remote}")
            .cacheControl(okhttp3.CacheControl.FORCE_NETWORK)
            .build()
        val downloaded: Bitmap? = kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
            val call = themeImageHttp.newCall(req)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                    if (continuation.isActive) continuation.resume(null)
                }

                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                    val decoded = try {
                        response.use {
                            if (!continuation.isActive || !it.isSuccessful) null
                            else readThemeBitmapResponse(it, file, plan, edge) { continuation.isActive }
                        }
                    } catch (_: Exception) {
                        null
                    }
                    if (continuation.isActive) continuation.resume(decoded)
                }
            })
        }
        if (downloaded != null) LoadedThemeImage(downloaded, true) else {
            val fallback = existing ?: themeCacheCandidates(dir, plan, cleanup = false)
                .firstNotNullOfOrNull(::decodeFile)
            // Never cache old pixels as if the requested version had loaded.
            fallback?.let { LoadedThemeImage(it, false) }
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

private fun readThemeBitmapResponse(
    response: okhttp3.Response,
    file: java.io.File,
    plan: ThemeImagePlan,
    edge: Int,
    active: () -> Boolean,
): Bitmap? {
    val body = response.body ?: return null
    val expected = body.contentLength()
    if (expected > MAX_THEME_IMAGE_BYTES) return null
    val tmp = java.io.File.createTempFile("theme-", ".jpg", file.parentFile)
    try {
        var written = 0L
        body.byteStream().use { ins ->
            tmp.outputStream().use { outs ->
                val buffer = ByteArray(8192)
                while (true) {
                    if (!active()) return null
                    val size = ins.read(buffer)
                    if (size < 0) break
                    written += size
                    if (written > MAX_THEME_IMAGE_BYTES) return null
                    outs.write(buffer, 0, size)
                }
            }
        }
        if (!active() || (expected >= 0 && expected != written)) return null
        val decoded = decodeThemeBitmap(edge, active) { tmp.inputStream() } ?: return null
        synchronized(themePublishLocks[themeStripe(plan.source)]) {
            if (!active()) return null
            try {
                android.system.Os.rename(tmp.absolutePath, file.absolutePath)
            } catch (_: android.system.ErrnoException) {
                return decoded // Keep the old disk image when caching is unavailable.
            }
            // Enumerate fresh candidates after a successful atomic rename, under
            // the same source lock. An unavailable plan must not delete anything.
            file.parentFile?.let { dir ->
                themeCacheCandidates(dir, plan, cleanup = true).forEach { it.delete() }
            }
        }
        return decoded
    } finally {
        tmp.delete()
    }
}
