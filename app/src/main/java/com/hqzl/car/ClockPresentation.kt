package com.hqzl.car

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class ClockText(
    val time: String, val week: String, val cn: String, val slash: String,
    val pill: String, val greeting: String, val en: String,
)

private val fallbackTime = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
private val fallbackDate = DateTimeFormatter.ofPattern("MM / dd", Locale.US)
private val fallbackEnglish = DateTimeFormatter.ofPattern("MMM · dd · EEEE", Locale.US)
private val fallbackWeek = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
@Volatile private var lastClockText: Pair<LocalDateTime, ClockText>? = null

private fun clockText(t: LocalDateTime): ClockText {
    lastClockText?.let { (key, value) -> if (key == t) return value }
    // The renderer supplies one Android local-time snapshot. No clock or timezone crosses Rust.
    val wire = try {
        RustAppCore.clockDisplay(t.monthValue, t.dayOfMonth, t.dayOfWeek.value, t.hour, t.minute)
    } catch (_: LinkageError) {
        null
    }
    val text = if (wire?.size == 7) {
        ClockText(wire[0], wire[1], wire[2], wire[3], wire[4], wire[5], wire[6])
    } else {
        val week = fallbackWeek[t.dayOfWeek.value - 1]
        val day = "${t.monthValue}月${t.dayOfMonth}日"
        ClockText(t.format(fallbackTime), week, "$day · $week", "${t.format(fallbackDate)}  $week",
            "$day $week", when (t.hour) {
                in 0..4 -> "夜深了"
                in 5..10 -> "早上好"
                in 11..12 -> "中午好"
                in 13..17 -> "下午好"
                else -> "晚上好"
            }, t.format(fallbackEnglish).uppercase(Locale.US))
    }
    lastClockText = t to text
    return text
}

fun hqHM(t: LocalDateTime): String = clockText(t).time
fun hqWeekCn(t: LocalDateTime): String = clockText(t).week
fun hqDateCn(t: LocalDateTime): String = clockText(t).cn
fun hqDateSlash(t: LocalDateTime): String = clockText(t).slash
fun hqDatePill(t: LocalDateTime): String = clockText(t).pill
fun hqGreeting(t: LocalDateTime): String = clockText(t).greeting
fun hqDateEn(t: LocalDateTime): String = clockText(t).en
