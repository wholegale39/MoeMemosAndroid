package me.mudkip.moememos.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.skydoves.sandwich.suspendOnSuccess
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.mudkip.moememos.MainActivity
import me.mudkip.moememos.R
import me.mudkip.moememos.data.local.entity.MemoEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * flomo 5.7.0 的其余 12 个小组件（取证自 APK manifest / res/xml）：
 *
 * | kind | flomo receiver | 最小尺寸 |
 * |---|---|---|
 * | WEEK_GRID / WEEK_BAR | WeekCountGridWidget / WeekCountBarWidget | 110×110dp |
 * | MONTH_GRID / MONTH_BAR | MonthCountGridWidget / MonthCountBarWidget | 300×110dp |
 * | DAY_SEARCH / NIGHT_SEARCH | DaySearchWidget / NightSearchWidget | 300×40dp |
 * | TOP_BIG / TOP_SMALL | TopBigWidget / TopSmallWidget | 300×250 / 300×110dp |
 * | DAY_BIG / DAY_SMALL / DAY_TINY | DayBigWidget / DaySmallWidget / DayTinyWidget | 300×250 / 300×110 / 110×110dp |
 * | QUICK_ENTRY | QuickEntryWidget | 110×110dp |
 */
enum class FlomoExtraWidgetKind(val key: String) {
    WEEK_GRID("week_grid"),
    WEEK_BAR("week_bar"),
    MONTH_GRID("month_grid"),
    MONTH_BAR("month_bar"),
    DAY_SEARCH("day_search"),
    NIGHT_SEARCH("night_search"),
    TOP_BIG("top_big"),
    TOP_SMALL("top_small"),
    DAY_BIG("day_big"),
    DAY_SMALL("day_small"),
    DAY_TINY("day_tiny"),
    QUICK_ENTRY("quick_entry"),
}

class FlomoExtraGlanceWidget(private val kind: FlomoExtraWidgetKind) : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val memoService = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        ).memoService()
        var loaded: List<MemoEntity> = emptyList()
        withContext(Dispatchers.IO) {
            runCatching {
                memoService.getRepository().listMemos().suspendOnSuccess {
                    loaded = data.filter { !it.archived && !it.isDeleted }
                }
            }
        }
        val memos = loaded
        provideContent {
            GlanceTheme {
                ExtraWidgetContent(context, kind, memos)
            }
        }
    }
}

@Composable
private fun ExtraWidgetContent(context: Context, kind: FlomoExtraWidgetKind, memos: List<MemoEntity>) {
    when (kind) {
        FlomoExtraWidgetKind.WEEK_GRID -> CountCard(context, memos, days = 7, grid = true, title = "本周")
        FlomoExtraWidgetKind.WEEK_BAR -> CountCard(context, memos, days = 7, grid = false, title = "本周")
        FlomoExtraWidgetKind.MONTH_GRID -> CountCard(context, memos, days = 30, grid = true, title = "本月")
        FlomoExtraWidgetKind.MONTH_BAR -> CountCard(context, memos, days = 30, grid = false, title = "本月")
        FlomoExtraWidgetKind.DAY_SEARCH -> SearchBarCard(context, night = false)
        FlomoExtraWidgetKind.NIGHT_SEARCH -> SearchBarCard(context, night = true)
        FlomoExtraWidgetKind.TOP_BIG -> MemoCard(context, memos, top = true, size = CardSize.BIG)
        FlomoExtraWidgetKind.TOP_SMALL -> MemoCard(context, memos, top = true, size = CardSize.SMALL)
        FlomoExtraWidgetKind.DAY_BIG -> MemoCard(context, memos, top = false, size = CardSize.BIG)
        FlomoExtraWidgetKind.DAY_SMALL -> MemoCard(context, memos, top = false, size = CardSize.SMALL)
        FlomoExtraWidgetKind.DAY_TINY -> MemoCard(context, memos, top = false, size = CardSize.TINY)
        FlomoExtraWidgetKind.QUICK_ENTRY -> QuickEntryCard(context)
    }
}

private fun extraColor(color: Color) = ColorProvider(day = color, night = color)
private val ExtraGray = extraColor(Color(0xFF9D9D9D))
private val ExtraFaint = extraColor(Color(0xFFBDBDBD))
private val ExtraDark = extraColor(Color(0xFF323232))
private val ExtraGreen = extraColor(Color(0xFF30CF79))
private val ExtraWhite = extraColor(Color.White)

private fun dailyCounts(memos: List<MemoEntity>, days: Int): List<Int> {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val counts = IntArray(days)
    memos.forEach { memo ->
        val date = memo.date.atZone(zone).toLocalDate()
        val diff = java.time.temporal.ChronoUnit.DAYS.between(date, today).toInt()
        if (diff in 0 until days) counts[days - 1 - diff] += 1
    }
    return counts.toList()
}

/** 计数类：本周 / 本月，方格或柱状。 */
@Composable
private fun CountCard(
    context: Context,
    memos: List<MemoEntity>,
    days: Int,
    grid: Boolean,
    title: String,
) {
    val counts = dailyCounts(memos, days)
    val total = counts.sum()
    val max = (counts.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_quick_bg))
            .clickable(actionStartActivity(createExtraOpenAppIntent(context)))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = title, style = TextStyle(color = ExtraGray, fontSize = 11.sp))
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = total.toString(),
                style = TextStyle(color = ExtraDark, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            )
            Text(
                text = " 条",
                style = TextStyle(color = ExtraGray, fontSize = 11.sp)
            )
        }
        Spacer(modifier = GlanceModifier.height(8.dp))
        if (grid && days > 15) {
            // 30 天：两行，每行 15 格
            Column {
                counts.chunked(15).forEach { row ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        row.forEach { c ->
                            Spacer(
                                modifier = GlanceModifier
                                    .width(8.dp)
                                    .height(8.dp)
                                    .background(
                                        ImageProvider(
                                            if (c > 0) R.drawable.widget_dot_on else R.drawable.widget_dot_off
                                        )
                                    )
                            )
                            Spacer(modifier = GlanceModifier.width(4.dp))
                        }
                    }
                    Spacer(modifier = GlanceModifier.height(4.dp))
                }
            }
        } else if (grid) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                counts.forEach { c ->
                    Spacer(
                        modifier = GlanceModifier
                            .width(8.dp)
                            .height(20.dp)
                            .background(
                                ImageProvider(
                                    if (c > 0) R.drawable.widget_dot_on else R.drawable.widget_dot_off
                                )
                            )
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                counts.forEach { c ->
                    val barHeight = (8 + 24 * c / max).dp
                    Spacer(
                        modifier = GlanceModifier
                            .width(if (days > 15) 4.dp else 8.dp)
                            .height(barHeight)
                            .background(
                                ImageProvider(
                                    if (c > 0) R.drawable.widget_dot_on else R.drawable.widget_dot_off
                                )
                            )
                    )
                    Spacer(modifier = GlanceModifier.width(if (days > 15) 3.dp else 4.dp))
                }
            }
        }
    }
}

/** 搜索条：日间白底 / 夜间深底，点击进搜索页。 */
@Composable
private fun SearchBarCard(context: Context, night: Boolean) {
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(
                ImageProvider(
                    if (night) R.drawable.widget_search_night_bg else R.drawable.widget_quick_bg
                )
            )
            .clickable(actionStartActivity(createSearchIntent(context)))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            provider = ImageProvider(R.drawable.flomo_ic_lucide_search),
            contentDescription = null,
            modifier = GlanceModifier.size(16.dp),
            colorFilter = ColorFilter.tint(if (night) ExtraFaint else ExtraGray)
        )
        Spacer(modifier = GlanceModifier.width(8.dp))
        Text(
            text = "搜索笔记",
            style = TextStyle(color = if (night) ExtraFaint else ExtraGray, fontSize = 14.sp)
        )
    }
}

private enum class CardSize { BIG, SMALL, TINY }

/** 置顶 / 每日回顾的卡片式小组件。 */
@Composable
private fun MemoCard(context: Context, memos: List<MemoEntity>, top: Boolean, size: CardSize) {
    val pool = if (top) memos.filter { it.pinned }.ifEmpty { memos } else memos
    val memo = pool.shuffled().firstOrNull()
    val label = if (top) "置顶" else "每日回顾"
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_quick_bg))
            .clickable(
                actionStartActivity(
                    if (memo != null) createExtraViewMemoIntent(context, memo.identifier)
                    else createExtraOpenAppIntent(context)
                )
            )
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = TextStyle(
                    color = ExtraGreen,
                    fontSize = if (size == CardSize.TINY) 11.sp else 12.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            if (size != CardSize.TINY) {
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = memo?.let { formatMemoDate(it.date) } ?: "",
                    style = TextStyle(color = ExtraFaint, fontSize = 11.sp)
                )
            }
        }
        Spacer(modifier = GlanceModifier.height(6.dp))
        if (memo == null) {
            Text(
                text = "还没有笔记",
                style = TextStyle(color = ExtraGray, fontSize = 13.sp)
            )
        } else {
            val maxLines = when (size) {
                CardSize.BIG -> 12
                CardSize.SMALL -> 4
                CardSize.TINY -> 5
            }
            Text(
                text = cleanMemoText(memo.content, if (size == CardSize.TINY) 90 else 260),
                style = TextStyle(
                    color = ExtraDark,
                    fontSize = when (size) {
                        CardSize.BIG -> 15.sp
                        CardSize.SMALL -> 14.sp
                        CardSize.TINY -> 12.sp
                    }
                ),
                maxLines = maxLines
            )
        }
    }
}

/** 快速录入（对应 flomo 的 QuickEntryWidget：体积小、点击即写）。 */
@Composable
private fun QuickEntryCard(context: Context) {
    val action = actionStartActivity(createExtraNewMemoIntent(context))
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_quick_bg))
            .clickable(action)
            .padding(12.dp)
    ) {
        Text(
            text = "memos",
            style = TextStyle(color = ExtraGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "记一笔", style = TextStyle(color = ExtraGray, fontSize = 13.sp))
            Spacer(modifier = GlanceModifier.defaultWeight())
            Box(
                modifier = GlanceModifier
                    .size(36.dp)
                    .background(ImageProvider(R.drawable.widget_quick_plus))
                    .clickable(action),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.flomo_ic_home_input_plus),
                    contentDescription = null,
                    modifier = GlanceModifier.size(14.dp),
                    colorFilter = ColorFilter.tint(ExtraWhite)
                )
            }
        }
    }
}

private fun cleanMemoText(content: String, limit: Int): String {
    val flat = content.replace(Regex("\\s+"), " ").trim()
    return if (flat.length > limit) flat.take(limit) + "…" else flat
}

private fun formatMemoDate(date: Instant): String =
    DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.systemDefault()).format(date)

private fun createExtraOpenAppIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

private fun createExtraNewMemoIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_NEW_MEMO
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

private fun createSearchIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_SEARCH
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

private fun createExtraViewMemoIntent(context: Context, memoId: String): Intent =
    Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_VIEW_MEMO
        putExtra(MainActivity.EXTRA_MEMO_ID, memoId)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

// ── Receivers（对应 flomo 的 12 个 receiver 类名习惯） ──

class WeekCountGridWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FlomoExtraGlanceWidget(FlomoExtraWidgetKind.WEEK_GRID)
}

class WeekCountBarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FlomoExtraGlanceWidget(FlomoExtraWidgetKind.WEEK_BAR)
}

class MonthCountGridWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FlomoExtraGlanceWidget(FlomoExtraWidgetKind.MONTH_GRID)
}

class MonthCountBarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FlomoExtraGlanceWidget(FlomoExtraWidgetKind.MONTH_BAR)
}

class DaySearchWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FlomoExtraGlanceWidget(FlomoExtraWidgetKind.DAY_SEARCH)
}

class NightSearchWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FlomoExtraGlanceWidget(FlomoExtraWidgetKind.NIGHT_SEARCH)
}

class TopBigWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FlomoExtraGlanceWidget(FlomoExtraWidgetKind.TOP_BIG)
}

class TopSmallWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FlomoExtraGlanceWidget(FlomoExtraWidgetKind.TOP_SMALL)
}

class DayBigWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FlomoExtraGlanceWidget(FlomoExtraWidgetKind.DAY_BIG)
}

class DaySmallWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FlomoExtraGlanceWidget(FlomoExtraWidgetKind.DAY_SMALL)
}

class DayTinyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FlomoExtraGlanceWidget(FlomoExtraWidgetKind.DAY_TINY)
}

class QuickEntryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FlomoExtraGlanceWidget(FlomoExtraWidgetKind.QUICK_ENTRY)
}
