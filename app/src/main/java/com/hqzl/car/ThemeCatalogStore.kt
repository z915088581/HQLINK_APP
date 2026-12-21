package com.hqzl.car

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Android adapter for the Rust catalog reducer. No theme list crosses the state JNI. */
object HqThemeStore {
    private data class Snapshot(val state: CatalogState = CatalogState(), val themes: List<HqTheme> = listOf(defaultTheme))

    private var snapshot by mutableStateOf(Snapshot())
    private val ui = Handler(Looper.getMainLooper())
    val themes: List<HqTheme> get() = snapshot.themes
    val loaded: Boolean get() = snapshot.state.loaded
    val loading: Boolean get() = snapshot.state.loading
    val error: String? get() = snapshot.state.error
    val imageRefresh: Int get() = snapshot.state.generation

    fun load(ctx: Context, force: Boolean = false) {
        val app = ctx.applicationContext
        if (Looper.myLooper() != ui.looper) {
            ui.post { load(app, force) }
            return
        }
        val event = if (force) CatalogEvent.ForceRefresh else CatalogEvent.Load
        val effect = apply(event)
        if (effect == CatalogEffect.START_COLD || effect == CatalogEffect.START_WARM) {
            val token = snapshot.state.request
            Thread({ readCatalog(app, token, useDisk = effect == CatalogEffect.START_COLD) }, "hq-theme-catalog").start()
        }
    }

    /** Called only on the main thread; publish flags and list as one snapshot. */
    private fun apply(event: CatalogEvent, token: Long = 0L, list: List<HqTheme>? = null): Int {
        val prior = snapshot
        val choice = prior.state.change(event, SystemClock.elapsedRealtime(), token)
        val shown = when (choice.effect) {
            CatalogEffect.RENDER_DISK, CatalogEffect.RENDER_FRESH -> checkNotNull(list)
            else -> prior.themes
        }
        snapshot = Snapshot(choice.state, shown)
        return choice.effect
    }

    private fun readCatalog(app: Context, token: Long, useDisk: Boolean) {
        fun offer(event: CatalogEvent, list: List<HqTheme>? = null) {
            ui.post { apply(event, token, list) }
        }
        try {
            val cacheDir = File(app.filesDir, "theme_cache").apply { mkdirs() }
            val manifestFile = AtomicFile(File(cacheDir, "themes.json"))
            if (useDisk) {
                // Publish a validated disk catalog before waiting on the network.
                val cached = try {
                    parseCatalogOrNull(manifestFile.openRead().use(::readThemeJson))
                } catch (_: IOException) {
                    null
                }
                if (cached != null) offer(CatalogEvent.DiskValid, cached)
            }
            val bytes = readNetworkCatalog()
            val fresh = bytes?.let(::parseCatalogOrNull)
            if (bytes != null && fresh != null) {
                writeCatalog(manifestFile, bytes)
                offer(CatalogEvent.NetworkValid, fresh)
            } else {
                offer(CatalogEvent.NetworkUnavailable)
            }
        } catch (_: ThemeModuleException) {
            offer(CatalogEvent.ParserUnavailable)
        } catch (_: Exception) {
            offer(CatalogEvent.IoFailure)
        }
    }

    private fun parseCatalogOrNull(bytes: ByteArray): List<HqTheme>? = try {
        parseThemeManifest(bytes)
    } catch (e: ThemeModuleException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun readNetworkCatalog(): ByteArray? = try {
        val connection = URL(THEME_MANIFEST_URL).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8000
            connection.readTimeout = 10000
            connection.setRequestProperty("Accept", "application/json")
            if (connection.responseCode in 200..299) connection.inputStream.use(::readThemeJson) else null
        } finally {
            connection.disconnect()
        }
    } catch (_: IOException) {
        null
    }

    private fun writeCatalog(file: AtomicFile, bytes: ByteArray) {
        try {
            val out = file.startWrite()
            try {
                out.write(bytes)
                file.finishWrite(out)
            } catch (e: Exception) {
                file.failWrite(out)
                throw e
            }
        } catch (_: Exception) {
            // A validated network response is still usable in memory.
        }
    }
}

private class ThemeModuleException(cause: LinkageError) :
    IllegalStateException("原生主题模块无法加载", cause)

// Rust owns the external catalog schema. The stable DTO is mapped to Android colors here.
private fun parseThemeManifest(input: ByteArray): List<HqTheme> {
    val bytes = try {
        RustThemeManifest.normalize(input)
    } catch (e: LinkageError) {
        throw ThemeModuleException(e)
    } ?: throw java.io.IOException("主题清单无有效条目或格式错误")
    val arr = JSONArray(bytes.toString(Charsets.UTF_8))
    return buildList {
        add(defaultTheme)
        for (i in 0 until arr.length()) {
            val theme = arr.getJSONObject(i)
            add(HqTheme(
                theme.getString("id"),
                theme.getString("name"),
                theme.getBoolean("dark"),
                Color(theme.getInt("accentArgb")),
                if (theme.isNull("assetVersion")) null else theme.getString("assetVersion"),
                theme.getInt("style")
            ))
        }
    }
}

private fun readThemeJson(input: java.io.InputStream): ByteArray {
    val data = java.io.ByteArrayOutputStream()
    val bytes = ByteArray(4096)
    while (true) {
        val count = input.read(bytes)
        if (count < 0) break
        if (data.size() + count > 1024 * 1024) throw java.io.IOException("主题清单过大")
        data.write(bytes, 0, count)
    }
    return data.toByteArray()
}
