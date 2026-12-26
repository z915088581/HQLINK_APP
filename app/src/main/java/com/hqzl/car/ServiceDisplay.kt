package com.hqzl.car

import java.time.DateTimeException
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

internal data class ServiceDisplay(
    val guest: Boolean,
    val remainingKm: Int?,
    val oilLifePercent: Int?,
    val progressPercent: Int?,
    val dueMonth: YearMonth?,
    val cabinFilterKm: Int?,
    val planRows: List<Pair<String, String>>,
    val recordRows: List<Pair<String, String>>,
    val planNote: String,
    val recordsNote: String,
    val storeNote: String,
    val cloud: Boolean = false,
) {
    val remainingText get() = remainingKm?.let(::group) ?: "—"
    val remainingLine get() = remainingKm?.let { "剩余 ${group(it)} km" } ?: "暂无保养数据"
    val distanceLine get() = remainingKm?.let { "距下次保养 ${group(it)} km" } ?: "保养数据暂无"
    val oilText get() = oilLifePercent?.toString() ?: "—"
    val oilLabel get() = oilLifePercent?.let { "$it%" } ?: "—"
    val oilSpaced get() = oilLifePercent?.let { "$it %" } ?: "—"
    val oilUnit get() = if (oilLifePercent != null) "%" else ""
    val oilFraction get() = (oilLifePercent ?: 0) / 100f
    val planFraction get() = progressPercent?.div(100f)
    val completionNote get() = dueMonth?.let { "预计 $it 前完成" } ?: "保养数据暂未接入云端"
    val cabinFilterLine get() = cabinFilterKm?.let { "剩余 ${group(it)} km" } ?: if (guest) "—" else "下次保养检查"
    private fun group(v: Int) = String.format(Locale.US, "%,d", v)
}

internal object ServiceDisplayPolicy {
    private val items = listOf("机油机滤", "空气滤芯", "空调滤芯", "刹车油", "轮胎换位")
    private val status = listOf("暂无数据", "待保养", "已更换", "正常")
    private val kinds = listOf("基础保养", "首保", "轮胎动平衡", "购车交付检查")
    private val guestFixture = intArrayOf(1, 4300, 72, 32, 202703, 1200, 1, 2, 1, 3, 3, 4,
        20260612, 0, 480, 20251202, 1, 0, 20250820, 2, 120, 20250318, 3, 0)

    private val guest by lazy { load(true) }

    /**
     * 登录后使用红旗官方云端「保养计划 + 维保记录」（maintain-service）；
     * 云端加载中/失败时如实提示，不再用本地推算伪造维保记录。
     */
    fun guestPlaceholder(): ServiceDisplay = ServiceDisplay(
        guest = true,
        remainingKm = null,
        oilLifePercent = null,
        progressPercent = null,
        dueMonth = null,
        cabinFilterKm = null,
        planRows = listOf("保养计划" to "登录后同步"),
        recordRows = listOf("维保记录" to "登录后同步"),
        planNote = "登录后同步云端保养数据",
        recordsNote = "登录后同步云端维保记录",
        storeNote = "登录后同步定位并匹配附近红旗体验中心",
    )

    fun resolve(
        demo: Boolean,
        mileage: Int? = null,
        cloud: MaintCloudState = HqMaintenance.state,
    ): ServiceDisplay {
        if (demo) return guest
        if (cloud.plan != null || cloud.records.isNotEmpty()) return fromCloud(mileage, cloud)
        return pending(cloud)
    }

    private fun groupInt(v: Int) = String.format(Locale.US, "%,d", v)

    private fun summarizeMaterial(raw: String, prefix: String): String {
        var s = raw.trim().trimEnd('。', '.', '，', ',')
        if (s.startsWith(prefix)) s = s.removePrefix(prefix).trim()
        s = s.substringBefore("，").substringBefore(",").trim()
        return s
    }

    private fun monthOf(date: String?): YearMonth? {
        if (date.isNullOrBlank() || date.length < 7) return null
        return try {
            YearMonth.of(date.substring(0, 4).toInt(), date.substring(5, 7).toInt())
        } catch (_: Exception) {
            null
        }
    }

    private fun storeNoteText(): String {
        val ds = HqDealer.state
        val primary = ds.primary
        return when {
            primary != null -> "云端门店 · 已按车辆位置匹配附近红旗体验中心" +
                (primary.distanceLabel?.let { " · 最近 $it" } ?: "")
            ds.loading -> "正在匹配附近红旗体验中心…"
            ds.error != null -> "附近门店暂不可用：${ds.error}"
            ds.loaded -> "所在城市暂无红旗体验中心"
            else -> "同步定位后匹配附近门店"
        }
    }

    private fun fromCloud(mileage: Int?, cloud: MaintCloudState): ServiceDisplay {
        val plan = cloud.plan
        val records = cloud.records
        val currentKm = mileage
        val lastMileage = plan?.lastMileage ?: 0
        val startKm = plan?.mileageStart ?: 0
        val endKm = plan?.mileageEnd ?: 0
        val remaining: Int? = if (plan != null && startKm > 0 && currentKm != null) {
            (startKm - currentKm).coerceAtLeast(0)
        } else null
        val span = if (plan != null) (endKm - lastMileage).coerceAtLeast(1) else 0
        val progress: Int? = if (plan != null && span > 0 && currentKm != null) {
            (((currentKm - lastMileage) * 100f) / span).toInt().coerceIn(0, 100)
        } else null
        val oil: Int? = if (remaining != null && span > 0) {
            ((remaining * 100f) / span).toInt().coerceIn(0, 100)
        } else null
        val dueMonth = monthOf(plan?.nextStartDate)

        val planRows = ArrayList<Pair<String, String>>()
        if (plan != null) {
            val lastLine = listOf(
                plan.lastDateShort.takeIf { it.isNotEmpty() }.orEmpty(),
                plan.lastMileage.takeIf { it > 0 }?.let { "${groupInt(it)} km" }.orEmpty(),
            ).filter { it.isNotEmpty() }.joinToString(" · ")
            if (lastLine.isNotEmpty()) planRows += "上次保养" to lastLine
            if (plan.lastDealer.isNotEmpty()) planRows += "上次门店" to plan.lastDealer
            val nextTime = listOf(plan.nextStartShort, plan.nextEndShort)
                .filter { it.isNotEmpty() }.distinct().joinToString(" 至 ")
            if (nextTime.isNotEmpty()) planRows += "建议时间" to nextTime
            if (startKm > 0) {
                val mile = if (endKm > startKm) {
                    "${groupInt(startKm)} – ${groupInt(endKm)} km"
                } else "${groupInt(startKm)} km"
                planRows += "建议里程" to mile
            }
            val replace = summarizeMaterial(plan.fixedMaterial, "本次保养需为您的爱车更换")
            if (replace.isNotEmpty()) planRows += "更换项目" to replace
            val check = summarizeMaterial(plan.checkMaterial, "本次保养需对您的爱车进行")
            if (check.isNotEmpty()) planRows += "检查项目" to check
        }

        val recordRows = if (records.isNotEmpty()) {
            records.take(12).map { r ->
                val left = "${r.dateShort.ifEmpty { "--" }} · ${r.type.ifEmpty { "维保" }}"
                val right = if (r.mileage > 0) "${groupInt(r.mileage)} km" else "—"
                left to right
            }
        } else {
            listOf("云端维保记录" to (cloud.error ?: if (cloud.loading) "加载中…" else "暂无记录"))
        }

        val stamp = HqMaintenance.updatedLabel(cloud.updatedAt)
        val stale = if (cloud.error != null && !cloud.loading) " · 刷新失败，显示上次云端缓存" else ""
        val planNote = if (plan != null) {
            "云端保养计划" + (if (stamp.isNotEmpty()) " · $stamp" else "") + stale
        } else if (cloud.loading) "正在从红旗云端同步保养计划…"
        else "云端保养计划暂不可用：" + (cloud.error ?: "请稍后重试")

        val recordsNote = if (records.isNotEmpty()) {
            val latestDealer = records.firstOrNull()?.dealer.orEmpty()
            "云端维保记录 · 共 ${records.size} 次" +
                (if (latestDealer.isNotEmpty()) " · 最近 $latestDealer" else "") +
                (if (stamp.isNotEmpty()) " · $stamp" else "") + stale
        } else if (cloud.loading) "正在从红旗云端同步维保记录…"
        else "云端维保记录暂不可用：" + (cloud.error ?: "请稍后重试")

        return ServiceDisplay(
            guest = false,
            remainingKm = remaining,
            oilLifePercent = oil,
            progressPercent = progress,
            dueMonth = dueMonth,
            cabinFilterKm = null,
            planRows = planRows.ifEmpty { listOf("云端保养计划" to (cloud.error ?: "加载中…")) },
            recordRows = recordRows,
            planNote = planNote,
            recordsNote = recordsNote,
            storeNote = storeNoteText(),
            cloud = true,
        )
    }

    private fun pending(cloud: MaintCloudState): ServiceDisplay {
        val msg = cloud.error ?: if (cloud.loading) "云端同步中…" else "云端暂无维保数据"
        return ServiceDisplay(
            guest = false,
            remainingKm = null,
            oilLifePercent = null,
            progressPercent = null,
            dueMonth = null,
            cabinFilterKm = null,
            planRows = listOf("云端保养计划" to msg),
            recordRows = listOf("云端维保记录" to msg),
            planNote = if (cloud.loading) "正在从红旗云端同步保养计划…" else "云端保养计划暂不可用：$msg",
            recordsNote = if (cloud.loading) "正在从红旗云端同步维保记录…" else "云端维保记录暂不可用：$msg",
            storeNote = storeNoteText(),
            cloud = false,
        )
    }

    private fun load(demo: Boolean): ServiceDisplay {
        val rows = try { RustAppCore.serviceDisplay(demo) } catch (_: LinkageError) { null }
        return rows?.let { decode(demo, it) } ?: requireNotNull(decode(demo, guestFixture))
    }

    internal fun decode(demo: Boolean, wire: IntArray): ServiceDisplay? {
        if (wire.size < 12 || wire[0] != 1 || wire[11] !in 0..4 || wire.size != 12 + wire[11] * 3) return null
        if (!demo) return null
        if ((6..10).any { wire[it] !in status.indices } || wire[2] !in -1..100 || wire[3] !in -1..100) return null
        val m = try { wire[4].takeIf { it >= 0 }?.let { YearMonth.of(it / 100, it % 100) } }
            catch (_: DateTimeException) { return null }
        val records = ArrayList<Pair<String, String>>(wire[11])
        for (row in 0 until wire[11]) {
            val ix = 12 + row * 3
            val day = wire[ix]
            val date = try { LocalDate.of(day / 10000, day / 100 % 100, day % 100) }
                catch (_: DateTimeException) { return null }
            val name = kinds.getOrNull(wire[ix + 1]) ?: return null
            val price = wire[ix + 2].takeIf { it >= 0 } ?: return null
            records += "$date · $name" to "￥$price"
        }
        return ServiceDisplay(
            guest = demo,
            remainingKm = wire[1].takeIf { it >= 0 },
            oilLifePercent = wire[2].takeIf { it >= 0 },
            progressPercent = wire[3].takeIf { it >= 0 },
            dueMonth = m,
            cabinFilterKm = wire[5].takeIf { it >= 0 },
            planRows = items.mapIndexed { i, name -> name to status[wire[6 + i]] },
            recordRows = records.ifEmpty { listOf("暂无服务记录" to "—") },
            planNote = "游客演示 · 非实车保养数据",
            recordsNote = "游客演示 · 非真实服务记录",
            storeNote = "游客演示 · 非实时门店信息",
        )
    }
}