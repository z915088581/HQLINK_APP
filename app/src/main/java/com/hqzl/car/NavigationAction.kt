package com.hqzl.car

// Stable wire event ids mirrored by Rust navigation.rs.
internal enum class NavigationAction(val code: Int) {
    SelectTab(0), OpenSubpage(1), CloseSubpage(2), OpenRadial(3), CloseRadial(4), Back(5),
}

/**
 * Stable keys are kept for older theme callbacks and saved state. Only explicitly
 * listed presentation pages may reopen on activity recreation; operations and
 * pages with personal vehicle/account content require a new user action.
 */
internal enum class SubpageRoute(val key: String, val title: String, val restorable: Boolean = false) {
    DRIVE("drive", "驾驶数据"),
    PHOTO("photo", "停车拍照"),
    AID("aid", "急救呼叫"),
    ALL_CONTROLS("allctrl", "全部控制"),
    ARCHIVE("archive", "车辆档案"),
    PLAN("plan", "保养计划", restorable = true),
    RECORDS("records", "服务记录", restorable = true),
    RIGHTS("rights", "服务权益", restorable = true),
    STORE("store", "附近门店"),
    FEEDBACK("feedback", "在线反馈"),
    PRIVACY("privacy", "隐私安全"),
    HISTORY("history", "历史版本"),
    LOGIN("login", "登录"),
    THEMES("themes", "主题商店", restorable = true),
    PROFILE("profile", "个人资料"),
    SYNC("sync", "多设备同步登录");

    companion object {
        private val byKey = entries.associateBy(SubpageRoute::key)

        fun fromKey(key: String?): SubpageRoute? = key?.let(byKey::get)
    }
}

private const val TAB_MASK = 3
private const val SUBPAGE = 4
private const val RADIAL = 8

/** Android-only payloads. Route names and pointer coordinates aren't sent to JNI. */
internal data class AppNavigation(
    val tab: Int = 0,
    val subpage: SubpageRoute? = null,
    val radial: RadialState? = null,
) {
    fun savedSubpageKey(): String = subpage?.takeIf { it.restorable }?.key.orEmpty()

    companion object {
        /** Intentionally omits the transient radial menu and its window coordinates. */
        fun restore(tab: Int?, subpageKey: String?): AppNavigation {
            if (tab == null || tab !in 0..2) return AppNavigation()
            return AppNavigation(tab, SubpageRoute.fromKey(subpageKey)?.takeIf { it.restorable })
        }
    }

    fun change(
        action: NavigationAction,
        selected: Int = tab,
        route: SubpageRoute? = null,
        anchor: RadialState? = null,
    ): AppNavigation {
        if (action == NavigationAction.OpenSubpage && route == null) return this
        if (action == NavigationAction.OpenRadial && anchor == null) return this
        val state = tab or (if (subpage != null) SUBPAGE else 0) or (if (radial != null) RADIAL else 0)
        val next = try {
            RustAppCore.navigationNext(state, action.code, selected)
        } catch (_: LinkageError) {
            // If a damaged install lost its native library, retain basic offline navigation.
            when (action) {
                NavigationAction.SelectTab -> if (subpage == null && selected in 0..2)
                    (state and TAB_MASK.inv()) or selected else -1
                NavigationAction.OpenSubpage -> state or SUBPAGE
                NavigationAction.CloseSubpage -> state and SUBPAGE.inv()
                NavigationAction.OpenRadial -> state or RADIAL
                NavigationAction.CloseRadial -> state and RADIAL.inv()
                NavigationAction.Back -> if (subpage != null) state and SUBPAGE.inv() else state and RADIAL.inv()
            }
        }
        if (next < 0) return this
        return AppNavigation(
            tab = next and TAB_MASK,
            subpage = when {
                next and SUBPAGE == 0 -> null
                action == NavigationAction.OpenSubpage -> route
                else -> subpage
            },
            radial = when {
                next and RADIAL == 0 -> null
                action == NavigationAction.OpenRadial -> anchor
                else -> radial
            },
        )
    }
}
