package com.hqzl.car

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/** Owns local UI preferences only. Account settings and network cache are separate. */
object HqThemeState {
    private const val PREF = "hq_ui"
    private const val ID = "theme_id"
    private const val NAME = "theme_name"
    private const val DARK = "theme_dark"
    private const val ACCENT = "theme_accent"

    var current by mutableStateOf(defaultTheme)
        private set

    /** 恢复偏好不依赖主题商店是否已联网。 */
    fun init(ctx: Context) {
        try {
            val prefs = ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            val id = prefs.getString(ID, "") ?: ""
            when (ThemeSelectionPolicy.restore(id)) {
                ThemeRestore.KEEP -> Unit
                ThemeRestore.BUILT_IN -> current = defaultTheme
                ThemeRestore.SAVED -> current = HqTheme(
                    id,
                    prefs.getString(NAME, id) ?: id,
                    prefs.getBoolean(DARK, false),
                    Color(prefs.getInt(ACCENT, 0xFF888888.toInt())),
                )
                ThemeRestore.REPAIR -> publishAndSave(ctx, defaultTheme)
            }
        } catch (_: Exception) {
            // Do not overwrite an unreadable preference or partially publish a theme.
        }
    }

    fun apply(ctx: Context, theme: HqTheme) {
        if (ThemeSelectionPolicy.accepts(theme.id)) publishAndSave(ctx, theme)
    }

    private fun publishAndSave(ctx: Context, theme: HqTheme) {
        current = theme
        try {
            ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString(ID, theme.id)
                .putString(NAME, theme.name)
                .putBoolean(DARK, theme.dark)
                .putInt(ACCENT, theme.accent.toArgb())
                .apply()
        } catch (_: Exception) {
            // Leave the user's choice visible for this session if the write fails.
        }
    }
}
