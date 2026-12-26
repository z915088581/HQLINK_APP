package com.hqzl.car

// Minimal stand-ins for Android-only payloads. Compile outside the Android app,
// against the production NavigationAction, ThemeStoreProjection and RustAppCore.
data class RadialState(val index: Int, val coordinate: Int)
data class HqTheme(val id: String, val cat: Int, val sub: String = "", val dark: Boolean = false)
data class HqCategory(val key: String, val name: String)

fun main(args: Array<String>) {
    val mode = args.singleOrNull() ?: "native"
    require(mode == "native" || mode == "fallback")
    val probe = runCatching { RustAppCore.navigationNext(0, 0, 1) }
    if (mode == "native") check(probe.getOrThrow() == 1)
    else check(probe.exceptionOrNull() is LinkageError)

    val home = AppNavigation()
    val service = home.change(NavigationAction.SelectTab, selected = 1)
    val mine = service.change(NavigationAction.SelectTab, selected = 2)
    check(service.tab == 1 && mine.tab == 2)
    check(mine.change(NavigationAction.SelectTab, selected = 3) === mine)
    check(mine.change(NavigationAction.Back) == mine)
    check(mine.change(NavigationAction.OpenSubpage) === mine)

    val existingRoutes = listOf(
        "themes", "drive", "allctrl", "archive", "plan", "records", "rights",
        "store", "feedback", "privacy", "about", "login", "profile", "sync",
    )
    check(SubpageRoute.entries.map { it.key }.toSet() == existingRoutes.toSet())
    check(SubpageRoute.entries.size == existingRoutes.size)
    check(listOf(null, "", " ", "Themes", "bio", "unknown").none { SubpageRoute.fromKey(it) != null })
    for (key in existingRoutes) {
        val route = checkNotNull(SubpageRoute.fromKey(key))
        val screen = mine.change(NavigationAction.OpenSubpage, route = route)
        check(screen.subpage == route && screen.tab == 2)
        check(screen.change(NavigationAction.SelectTab, selected = 1) === screen)
        check(screen.change(NavigationAction.Back) == mine)
        check(screen.change(NavigationAction.CloseSubpage) == mine)
    }
    val anchor = RadialState(2, 16)
    val both = mine.change(NavigationAction.OpenRadial, anchor = anchor)
        .change(NavigationAction.OpenSubpage, route = SubpageRoute.THEMES)
    val radial = both.change(NavigationAction.Back)
    check(radial.radial === anchor && radial.subpage == null && radial.tab == 2)
    check(radial.change(NavigationAction.Back) == mine)
    check(AppNavigation.restore(both.tab, both.savedSubpageKey()) == mine.copy(subpage = SubpageRoute.THEMES))
    check(AppNavigation.restore(radial.tab, radial.savedSubpageKey()) == mine)
    check(AppNavigation.restore(3, "themes") == home)
    check(AppNavigation.restore(null, "themes") == home)
    check(AppNavigation.restore(2, "unknown") == mine)
    val safe = setOf("themes", "plan", "records", "rights", "about")
    for (route in SubpageRoute.entries) {
        val screen = mine.copy(subpage = route, radial = anchor)
        val expected = route.takeIf { it.key in safe }
        check(screen.savedSubpageKey() == expected?.key.orEmpty())
        check(AppNavigation.restore(mine.tab, route.key) == mine.copy(subpage = expected))
    }

    val all = listOf(HqTheme("m2", 1, "通透"), HqTheme("m3", 3, "奢享"), HqTheme("night", 3, "夜宴"),
        HqTheme("x", 19, dark = true))
    // 一级分类数量由清单 categories 决定（categoryCount = 6），投影不再依赖固定 7 列。
    val magazine = projectThemeStore(all, 3, categoryCount = 6)
    check(magazine.active == 3 && magazine.themes.map { it.id } == listOf("m3", "night"))
    check(magazine.counts.contentEquals(intArrayOf(4, 1, 0, 2, 0, 0, 0)))
    // Second level stays in catalog order with per-sub counts.
    check(themeSubGroups(magazine.themes) == listOf(ThemeSubGroup("奢享", 1), ThemeSubGroup("夜宴", 1)))
    // 清单扩到 7 个大类（新增「概念」= 7）时统计列随之扩展。
    val concept = listOf(HqTheme("m2", 1, "通透"), HqTheme("a", 7, "暗夜"), HqTheme("h", 7, "墨绿"))
    val opened = projectThemeStore(concept, 7, categoryCount = 7)
    check(opened.active == 7 && opened.themes.map { it.id } == listOf("a", "h"))
    check(opened.counts.contentEquals(intArrayOf(3, 1, 0, 0, 0, 0, 0, 2)))
    // 未传 categoryCount 时按 cat 最大值推断；越界请求回落到「全部」。
    val inferred = projectThemeStore(all, 99)
    check(inferred.active == 0 && inferred.themes == all && inferred.counts.size == 20 && inferred.counts[19] == 1)
    check(themeSubGroups(all) == listOf(ThemeSubGroup("通透", 1), ThemeSubGroup("奢享", 1), ThemeSubGroup("夜宴", 1)))
    check(themeSubGroups(listOf(HqTheme("y", 1))).isEmpty())
    val reduced = projectThemeStore(all.take(1), magazine.active, categoryCount = 6)
    check(reduced.active == 0 && reduced.themes.single().id == "m2")
    check(projectThemeStore(all, reduced.active, categoryCount = 6).themes == all)
    println("Kotlin adapters passed ($mode): 14 typed routes, back priority, safe restoration, and data-driven theme filters.")
}
