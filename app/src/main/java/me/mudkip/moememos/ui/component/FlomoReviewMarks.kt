package me.mudkip.moememos.ui.component

import android.content.Context
import java.time.LocalDate

/**
 * flomo 首页「每日回顾」胶囊右上角那颗 6dp 红点，表示今天还没回顾过。
 * 这里只是一个本地日期标记，不涉及服务端，也不需要账号。
 */
object FlomoReviewMarks {
    private const val PREFS = "flomo_review_marks"
    private const val KEY_LAST_DATE = "last_review_date"

    fun reviewedToday(context: Context): Boolean {
        val saved = prefs(context).getString(KEY_LAST_DATE, null) ?: return false
        return saved == LocalDate.now().toString()
    }

    fun markReviewedToday(context: Context) {
        prefs(context).edit().putString(KEY_LAST_DATE, LocalDate.now().toString()).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
