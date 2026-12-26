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
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** 一级分类，由云端清单的 `categories` 数组下发（key + 中文名）。 */
data class HqCategory(val key: String, val name: String)

internal data class ParsedCatalog(val themes: List<HqTheme>, val categories: List<HqCategory>)

/** Android adapter for the Rust catalog reducer. No theme list crosses the state JNI. */
object HqThemeStore {
    private data class Snapshot(
        val state: CatalogState = CatalogState(),
        val themes: List<HqTheme> = listOf(defaultTheme),
        val categories: List<HqCategory> = emptyList(),
    )

    private var snapshot by mutableStateOf(Snapshot())
    private val ui = Handler(Looper.getMainLooper())
    val themes: List<HqTheme> get() = snapshot.themes
    val categories: List<HqCategory> get() = snapshot.categories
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
    private fun apply(
        event: CatalogEvent,
        token: Long = 0L,
        catalog: ParsedCatalog? = null,
    ): Int {
        val prior = snapshot
        val choice = prior.state.change(event, SystemClock.elapsedRealtime(), token)
        val rendered = when (choice.effect) {
            CatalogEffect.RENDER_DISK, CatalogEffect.RENDER_FRESH -> checkNotNull(catalog)
            else -> null
        }
        snapshot = Snapshot(
            state = choice.state,
            themes = rendered?.themes ?: prior.themes,
            categories = rendered?.categories ?: prior.categories,
        )
        return choice.effect
    }

    private fun readCatalog(app: Context, token: Long, useDisk: Boolean) {
        fun offer(event: CatalogEvent, catalog: ParsedCatalog? = null) {
            ui.post { apply(event, token, catalog) }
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

    private fun parseCatalogOrNull(bytes: ByteArray): ParsedCatalog? = try {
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

private const val PALETTE_SLOTS = 14

// Rust owns the external catalog schema. The stable DTO is mapped to Android colors here.
// Manifest v3 also carries `categories` (display order + labels) and `colors` (full palette);
// both are optional metadata read alongside the Rust-validated theme list.
private fun parseThemeManifest(input: ByteArray): ParsedCatalog {
    val bytes = try {
        RustThemeManifest.normalize(input)
    } catch (e: LinkageError) {
        throw ThemeModuleException(e)
    } ?: throw java.io.IOException("主题清单无有效条目或格式错误")
    val arr = JSONArray(bytes.toString(Charsets.UTF_8))

    var categories: List<HqCategory> = emptyList()
    val palettes = HashMap<String, List<Int>>()
    var defaultEntry = defaultTheme
    try {
        val raw = JSONObject(String(input, Charsets.UTF_8).removePrefix("\uFEFF"))
        categories = parseCategories(raw.optJSONArray("categories"))
        val list = raw.optJSONArray("themes")
        if (list != null) {
            for (i in 0 until list.length()) {
                val obj = list.optJSONObject(i) ?: continue
                val id = obj.optString("id", "")
                val parsed = parsePalette(obj.optJSONArray("colors"))
                if (id.isNotEmpty() && parsed != null) palettes[id] = parsed
                if (id == DEFAULT_THEME_ID) {
                    // Rust drops m2 from the normalized list because it is bundled; keep its
                    // manifest-owned category / sub / palette so the default theme stays data-driven.
                    val index = categories.indexOfFirst { it.key == obj.optString("cat", "") } + 1
                    defaultEntry = defaultTheme.copy(
                        cat = if (index > 0) index else defaultTheme.cat,
                        sub = obj.optString("sub", defaultTheme.sub).ifBlank { defaultTheme.sub },
                        layout = obj.optString("layout", "").takeIf { it.isNotEmpty() } ?: defaultTheme.layout,
                        dock = obj.optString("dock", "").takeIf { it.isNotEmpty() } ?: defaultTheme.dock,
                        colors = parsed ?: defaultTheme.colors,
                    )
                }
            }
        }
    } catch (_: Exception) {
        // taxonomy/palette metadata is optional; the validated theme list still renders.
    }

    val themes = buildList {
        add(defaultEntry)
        for (i in 0 until arr.length()) {
            val theme = arr.getJSONObject(i)
            val style = theme.getInt("style")
            val id = theme.getString("id")
            add(HqTheme(
                id = id,
                name = theme.getString("name"),
                dark = theme.getBoolean("dark"),
                accent = Color(theme.getInt("accentArgb")),
                assetVersion = if (theme.isNull("assetVersion")) null else theme.getString("assetVersion"),
                styleCode = style,
                cat = theme.optInt("cat", 0).takeIf { it > 0 } ?: (style + 1).coerceIn(1, 6),
                sub = if (theme.isNull("sub")) "" else theme.optString("sub", ""),
                layout = if (theme.isNull("layout")) null else theme.optString("layout", "").takeIf { it.isNotEmpty() },
                dock = if (theme.isNull("dock")) null else theme.optString("dock", "").takeIf { it.isNotEmpty() },
                colors = palettes[id],
            ))
        }
    }
    return ParsedCatalog(themes, categories)
}

private fun parseCategories(arr: JSONArray?): List<HqCategory> {
    if (arr == null) return emptyList()
    val out = ArrayList<HqCategory>()
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val key = obj.optString("key", "").trim()
        val name = obj.optString("name", "").trim()
        // Keep keys aligned with the Rust validator (ASCII layout keys, first 16 entries win).
        if (key.isEmpty() || key.length > 40 || !key.all { it.isLetterOrDigit() && it.code < 128 || it == '_' || it == '-' }) continue
        if (name.isEmpty()) continue
        out.add(HqCategory(key, name))
        if (out.size == 16) break
    }
    return out
}

private fun parsePalette(arr: JSONArray?): List<Int>? {
    if (arr == null || arr.length() != PALETTE_SLOTS) return null
    val out = ArrayList<Int>(PALETTE_SLOTS)
    for (i in 0 until PALETTE_SLOTS) {
        val hex = (arr.opt(i) as? String)?.trim()?.removePrefix("#") ?: return null
        if (hex.length != 8 || !hex.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
        out.add(hex.toLong(16).toInt())
    }
    return out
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