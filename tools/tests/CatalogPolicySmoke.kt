package com.hqzl.car

/** Host smoke test for the real Kotlin wire adapter and Rust JNI reducer. */
fun main() {
    val cold = CatalogState().change(CatalogEvent.Load, now = 100)
    check(cold.effect == CatalogEffect.START_COLD && cold.state.loading && !cold.state.loaded)
    val disk = cold.state.change(CatalogEvent.DiskValid, now = 101, token = cold.state.request)
    check(disk.effect == CatalogEffect.RENDER_DISK && disk.state.loading && disk.state.loaded)
    val forced = disk.state.change(CatalogEvent.ForceRefresh, now = 102)
    check(forced.effect == CatalogEffect.NONE && forced.state.generation == 1)
    check(forced.state.request == disk.state.request)
    val stale = forced.state.change(CatalogEvent.NetworkUnavailable, 103, forced.state.request).state
    check(stale.loaded && !stale.loading && stale.error == "正在使用上次的主题列表")
    check(stale.lastFreshAt == -1L)
    val warm = stale.change(CatalogEvent.Load, now = 104)
    check(warm.effect == CatalogEffect.START_WARM)
    val late = warm.state.change(CatalogEvent.NetworkValid, now = 105, token = forced.state.request)
    check(late.effect == CatalogEffect.NONE && late.state == warm.state)
    val fresh = warm.state.change(CatalogEvent.NetworkValid, now = 106, token = warm.state.request)
    check(fresh.effect == CatalogEffect.RENDER_FRESH && fresh.state.error == null)
    check(fresh.state.lastFreshAt == 106L)
    check(fresh.state.change(CatalogEvent.Load, now = 900_105).effect == CatalogEffect.NONE)
    check(fresh.state.change(CatalogEvent.Load, now = 900_106).effect == CatalogEffect.START_WARM)
    println("Rust catalog JNI/Kotlin adapter: cold, stale, force, warm, token and TTL passed.")
}
