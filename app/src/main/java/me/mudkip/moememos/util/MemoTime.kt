package me.mudkip.moememos.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Formats memo timestamps for the UI.
 *
 * Memos used to render `DateUtils.getRelativeTimeSpanString`, which for anything older
 * than a week collapses to a bare date and never shows the clock time at all - two
 * memos written the same afternoon looked identical. These helpers always keep the
 * time of day, and keep the date short when it is close to today.
 */
object MemoTime {

    private val timeOnly = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
    private val timeWithSeconds = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.getDefault())
    private val monthDay = DateTimeFormatter.ofPattern("M月d日", Locale.getDefault())
    private val fullDate = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.getDefault())
    private val isoDay = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.getDefault())
    private val stampFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.getDefault())

    /** List/card style: `今天 20:31`, `昨天 09:05`, `12月3日 22:10`, `2025年7月1日 08:00`. */
    fun short(instant: Instant, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
        val date = instant.atZone(zone).toLocalDate()
        val today = now.atZone(zone).toLocalDate()
        val time = timeOnly.format(instant.atZone(zone))
        return when {
            date == today -> "今天 $time"
            date == today.minusDays(1) -> "昨天 $time"
            date.year == today.year -> "${monthDay.format(date)} $time"
            else -> "${fullDate.format(date)} $time"
        }
    }

    /** Detail style: same as [short] but with seconds, for telling apart notes from one sitting. */
    fun full(instant: Instant, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
        val date = instant.atZone(zone).toLocalDate()
        val today = now.atZone(zone).toLocalDate()
        val time = timeWithSeconds.format(instant.atZone(zone))
        return when {
            date == today -> "今天 $time"
            date == today.minusDays(1) -> "昨天 $time"
            date.year == today.year -> "${monthDay.format(date)} $time"
            else -> "${fullDate.format(date)} $time"
        }
    }

    /**
     * flomo 卡片顶部的时间戳：**绝对时间** `2025-04-08 22:42`，不写「今天 / 昨天」。
     * 它的列表里每条笔记的时间都是这种 ISO 风格，扫一眼就能定位到具体哪天几点。
     */
    fun stamp(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        stampFormat.format(instant.atZone(zone))

    /** `2026-12-13`, used for day group headers. */
    fun dayHeader(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        isoDay.format(instant.atZone(zone))
}
