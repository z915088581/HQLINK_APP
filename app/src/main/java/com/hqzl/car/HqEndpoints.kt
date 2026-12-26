package com.hqzl.car

/**
 * 云端线路池：
 * - 主线路：moibox.fnos.net（fnOS 中转 /hqapi 前缀）
 * - 备用线路：hqlink.yokois.top（Cloudflare 橙云隧道，直连 moibox 服务，无 /hqapi 前缀）
 * 认证、历史/更新清单、反馈与受认证网关代理都通过当前线路访问；网络失败时在两线路间切换。
 */
object HqEndpoints {
    const val PRIMARY = "https://moibox.fnos.net/hqapi"
    const val BACKUP = "https://hqlink.yokois.top"
    private val ALL = listOf(PRIMARY, BACKUP)

    @Volatile
    private var activeBase: String = PRIMARY

    @JvmStatic
    fun active(): String = activeBase

    @JvmStatic
    fun candidates(): List<String> {
        val cur = activeBase
        return listOf(cur) + ALL.filter { it != cur }
    }

    @JvmStatic
    fun markOk(base: String) {
        if (ALL.contains(base)) activeBase = base
    }

    @JvmStatic
    fun markDown(base: String) {
        if (base == activeBase) activeBase = if (base == PRIMARY) BACKUP else PRIMARY
    }
}