package me.mudkip.moememos.ui.page.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import me.mudkip.moememos.R
import me.mudkip.moememos.ext.popBackStackIfLifecycleIsResumed
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.component.noRippleClick
import me.mudkip.moememos.viewmodel.LocalMemos
import me.mudkip.moememos.widget.DaySearchWidgetReceiver
import me.mudkip.moememos.widget.MemoryGlanceWidgetReceiver
import me.mudkip.moememos.widget.MonthCountBarWidgetReceiver
import me.mudkip.moememos.widget.MonthCountGridWidgetReceiver
import me.mudkip.moememos.widget.NightSearchWidgetReceiver
import me.mudkip.moememos.widget.QuickCaptureBrandWidgetReceiver
import me.mudkip.moememos.widget.QuickCaptureMindWidgetReceiver
import me.mudkip.moememos.widget.QuickCaptureWriteWidgetReceiver
import me.mudkip.moememos.widget.QuickEntryWidgetReceiver
import me.mudkip.moememos.widget.TopBigWidgetReceiver
import me.mudkip.moememos.widget.TopSmallWidgetReceiver
import me.mudkip.moememos.widget.WeekCountBarWidgetReceiver
import me.mudkip.moememos.widget.WeekCountGridWidgetReceiver

/**
 * 「添加小部件」页，照 flomo 新版截图还原：
 *
 * ```
 *  < 添加小部件
 *              快速创建
 *          一次点击快速记录
 *   ┌─────────┐   ┌─────────┐
 *   │What's…  │   │ memos   │     ← 三张快速记录预览卡（对应三个真实 Glance 小组件）
 *   │现在的…  │   │ 现在的… │
 *   │🌱 312…  │   │ 〰  ⊕   │
 *   └─────────┘   └─────────┘
 *    [添加到桌面]   [添加到桌面]
 *   ┌─────────┐
 *   │ 写点什么 │
 *   │ 🎙  💬+  │
 *   └─────────┘
 *    [添加到桌面]
 *              每日回顾
 *      解锁手机就能看，助力养成回顾习惯
 *   ┌────────────────────────┐
 *   │ ”            2022-12-12 │
 *   │ #创新 #Inbox 大多数情况…  │
 *   └────────────────────────┘
 * ```
 *
 * 「添加到桌面」真的调 `AppWidgetManager.requestPinAppWidget()`：
 * 前三个分别 pin 三种样式的快速记录小组件，每日回顾 pin 随机回顾（MemoryGlanceWidget）。
 * 「每日回顾」上的 PRO 徽章不画 —— 和侧边栏一样，这个站没有会员体系。
 */
@Composable
fun WidgetGalleryPage(navController: NavHostController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val memosViewModel = LocalMemos.current
    val memosCount = memosViewModel.memos.count()

    fun pin(receiver: Class<*>) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, receiver)
        if (!manager.isRequestPinAppWidgetSupported) {
            Toast.makeText(context, "当前桌面不支持一键添加，请在桌面上长按 → 小部件里添加", Toast.LENGTH_LONG).show()
            return
        }
        val requested = runCatching { manager.requestPinAppWidget(component, null, null) }.getOrDefault(false)
        if (requested) {
            Toast.makeText(context, R.string.drawer_add_widget_done.string, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "当前桌面不支持一键添加，请在桌面上长按 → 小部件里添加", Toast.LENGTH_LONG).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF9F9F9))
            .verticalScroll(rememberScrollState())
    ) {
        // 顶栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp)
                .padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .noRippleClick {
                        navController.popBackStackIfLifecycleIsResumed(lifecycleOwner)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_lucide_chevron_left),
                    contentDescription = stringResource(R.string.cancel),
                    modifier = Modifier.size(20.dp),
                    tint = Color(0xFF1F1F1F)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = R.string.widget_gallery_title.string,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F1F1F)
            )
        }

        Spacer(modifier = Modifier.height(26.dp))
        Text(
            text = R.string.widget_quick_create.string,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1F1F1F),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = R.string.widget_quick_create_sub.string,
            fontSize = 14.sp,
            color = Color(0xFF9D9D9D),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )

        Spacer(modifier = Modifier.height(22.dp))

        // 快速创建：前两张并排，第三张在第二行左侧
        Column(modifier = Modifier.padding(horizontal = 26.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(30.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    MindPreviewCard(
                        memosCount = memosCount,
                        modifier = Modifier.fillMaxWidth().height(140.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    AddToDesktopButton { pin(QuickCaptureMindWidgetReceiver::class.java) }
                }
                Column(modifier = Modifier.weight(1f)) {
                    BrandPreviewCard(modifier = Modifier.fillMaxWidth().height(140.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    AddToDesktopButton { pin(QuickCaptureBrandWidgetReceiver::class.java) }
                }
            }
            Spacer(modifier = Modifier.height(26.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(30.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    WritePreviewCard(modifier = Modifier.fillMaxWidth().height(116.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    AddToDesktopButton { pin(QuickCaptureWriteWidgetReceiver::class.java) }
                }
                Column(modifier = Modifier.weight(1f)) {
                    QuickEntryPreviewCard(modifier = Modifier.fillMaxWidth().height(116.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    AddToDesktopButton { pin(QuickEntryWidgetReceiver::class.java) }
                }
            }
        }

        Spacer(modifier = Modifier.height(34.dp))
        Text(
            text = R.string.widget_daily_review_title.string,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1F1F1F),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = R.string.widget_daily_review_sub.string,
            fontSize = 14.sp,
            color = Color(0xFF9D9D9D),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(20.dp))
        DailyReviewPreviewCard(modifier = Modifier.padding(horizontal = 30.dp))
        Spacer(modifier = Modifier.height(14.dp))
        AddToDesktopButton(modifier = Modifier.align(Alignment.CenterHorizontally)) {
            pin(MemoryGlanceWidgetReceiver::class.java)
        }

        // ── 统计（本周 / 本月的方格、柱状） ──
        Spacer(modifier = Modifier.height(34.dp))
        Text(
            text = R.string.widget_stats_title.string,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1F1F1F),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = R.string.widget_stats_sub.string,
            fontSize = 14.sp,
            color = Color(0xFF9D9D9D),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Column(modifier = Modifier.padding(horizontal = 26.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(30.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    StatsPreviewCard(week = true, grid = true, modifier = Modifier.fillMaxWidth().height(112.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    AddToDesktopButton { pin(WeekCountGridWidgetReceiver::class.java) }
                }
                Column(modifier = Modifier.weight(1f)) {
                    StatsPreviewCard(week = false, grid = false, modifier = Modifier.fillMaxWidth().height(112.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    AddToDesktopButton { pin(MonthCountBarWidgetReceiver::class.java) }
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(30.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    StatsPreviewCard(week = true, grid = false, modifier = Modifier.fillMaxWidth().height(112.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    AddToDesktopButton { pin(WeekCountBarWidgetReceiver::class.java) }
                }
                Column(modifier = Modifier.weight(1f)) {
                    StatsPreviewCard(week = false, grid = true, modifier = Modifier.fillMaxWidth().height(112.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    AddToDesktopButton { pin(MonthCountGridWidgetReceiver::class.java) }
                }
            }
        }

        // ── 搜索（日间 / 夜间） ──
        Spacer(modifier = Modifier.height(34.dp))
        Text(
            text = R.string.widget_search_title.string,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1F1F1F),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = R.string.widget_search_sub.string,
            fontSize = 14.sp,
            color = Color(0xFF9D9D9D),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Column(modifier = Modifier.padding(horizontal = 30.dp)) {
            SearchPreviewCard(night = false, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(12.dp))
            AddToDesktopButton { pin(DaySearchWidgetReceiver::class.java) }
            Spacer(modifier = Modifier.height(20.dp))
            SearchPreviewCard(night = true, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(12.dp))
            AddToDesktopButton { pin(NightSearchWidgetReceiver::class.java) }
        }

        // ── 置顶 ──
        Spacer(modifier = Modifier.height(34.dp))
        Text(
            text = R.string.widget_top_title.string,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1F1F1F),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = R.string.widget_top_sub.string,
            fontSize = 14.sp,
            color = Color(0xFF9D9D9D),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Column(modifier = Modifier.padding(horizontal = 30.dp)) {
            TopPreviewCard(big = true, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(14.dp))
            AddToDesktopButton { pin(TopBigWidgetReceiver::class.java) }
            Spacer(modifier = Modifier.height(20.dp))
            TopPreviewCard(big = false, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(14.dp))
            AddToDesktopButton { pin(TopSmallWidgetReceiver::class.java) }
        }
        Spacer(modifier = Modifier.height(32.dp))
    }
}

/** 卡片的统一外框：白底、18dp 圆角、极淡描边。 */
private fun Modifier.previewCard(height: Dp): Modifier {
    val shape = RoundedCornerShape(18.dp)
    return this
        .height(height)
        .clip(shape)
        .background(Color.White)
        .border(1.dp, Color(0xFFF0F0F0), shape)
}

@Composable
private fun MindPreviewCard(memosCount: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .previewCard(140.dp)
            .padding(14.dp)
    ) {
        Text(
            text = R.string.widget_preview_whats_on_mind.string,
            fontSize = 12.sp,
            color = Color(0xFFB5B5B5),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = R.string.composer_placeholder.string,
            fontSize = 17.sp,
            color = Color(0xFF9D9D9D),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.weight(1f))
        Text(text = "🌱", fontSize = 20.sp)
        Spacer(modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(13.dp)
                    .background(Color(0xFF30CF79))
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "$memosCount MEMOS",
                fontSize = 12.sp,
                color = Color(0xFF9D9D9D),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BrandPreviewCard(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .previewCard(140.dp)
            .padding(14.dp)
    ) {
        Text(
            text = "memos",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF30CF79)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = R.string.composer_placeholder.string,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF2B2B2B),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 波形胶囊
            Box(
                modifier = Modifier
                    .width(54.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color(0xFFF2F2F2)),
                contentAlignment = Alignment.Center
            ) {
                WaveformIcon()
            }
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF30CF79)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_home_input_plus),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Color.White
                )
            }
        }
    }
}

/** 五根小竖条组成的声波（卡片预览里那个「〰」）。 */
@Composable
private fun WaveformIcon() {
    Canvas(modifier = Modifier.size(width = 24.dp, height = 14.dp)) {
        val weights = floatArrayOf(0.45f, 0.95f, 0.6f, 0.85f, 0.4f)
        val barWidth = 2.2.dp.toPx()
        val gap = 2.6.dp.toPx()
        val total = weights.size * barWidth + (weights.size - 1) * gap
        var x = (size.width - total) / 2f
        val h = size.height
        weights.forEach { w ->
            val barHeight = h * w
            drawRoundRect(
                color = Color(0xFF30CF79),
                topLeft = Offset(x, (h - barHeight) / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
            x += barWidth + gap
        }
    }
}

@Composable
private fun WritePreviewCard(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .previewCard(116.dp)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(Color(0xFFF5F5F5))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_hub_pinwheel),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = Color(0xFF30CF79)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = R.string.widget_preview_write_something.string,
                fontSize = 13.sp,
                color = Color(0xFF9D9D9D)
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF5F5F5)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_home_input_mic),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Color(0xFF323232)
                )
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF5F5F5)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.AddComment,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Color(0xFF323232)
                )
            }
        }
    }
}

@Composable
private fun DailyReviewPreviewCard(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(1.dp, Color(0xFFF0F0F0), shape)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "\u201C",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFD8D8D8)
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = R.string.widget_preview_date.string,
                fontSize = 12.sp,
                color = Color(0xFFC4C4C4)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = R.string.widget_preview_quote.string,
            fontSize = 13.sp,
            lineHeight = 21.sp,
            color = Color(0xFF6B6B6B),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AddToDesktopButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .width(112.dp)
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF30CF79))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = R.string.widget_add_to_desktop.string,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
}

@Composable
private fun QuickEntryPreviewCard(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .previewCard(116.dp)
            .padding(14.dp)
    ) {
        Text(
            text = "memos",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF30CF79)
        )
        Spacer(modifier = Modifier.weight(1f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = R.string.widget_preview_quick_entry.string,
                fontSize = 13.sp,
                color = Color(0xFF9D9D9D)
            )
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF30CF79)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_home_input_plus),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = Color.White
                )
            }
        }
    }
}

/** 统计预览卡：本周/本月 + 大数字 + 迷你方格/柱状。 */
@Composable
private fun StatsPreviewCard(week: Boolean, grid: Boolean, modifier: Modifier = Modifier) {
    val weekCounts = listOf(1, 0, 3, 2, 0, 4, 2)
    val monthCounts = List(30) { i -> (i * 7 + 3) % 5 }
    val counts = if (week) weekCounts else monthCounts
    val total = if (week) 89 else 135
    Column(
        modifier = modifier
            .previewCard(112.dp)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "memos",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF30CF79)
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = (if (week) R.string.widget_preview_week else R.string.widget_preview_month).string,
                fontSize = 10.sp,
                color = Color(0xFFB5B5B5)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = total.toString(),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF323232)
            )
            Text(
                text = " " + R.string.widget_preview_count_unit.string,
                fontSize = 11.sp,
                color = Color(0xFF9D9D9D)
            )
            Spacer(modifier = Modifier.weight(1f))
            if (grid && week) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    counts.forEach { c ->
                        Box(
                            modifier = Modifier
                                .width(7.dp)
                                .height(18.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (c > 0) Color(0xFF30CF79) else Color(0xFFEDEDED))
                        )
                    }
                }
            } else if (grid) {
                Column {
                    counts.chunked(10).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            row.forEach { c ->
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(if (c > 0) Color(0xFF30CF79) else Color(0xFFEDEDED))
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            } else {
                val maxCount = (counts.maxOrNull() ?: 1).coerceAtLeast(1)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(if (week) 3.dp else 2.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    counts.forEach { c ->
                        val h = (6 + 22 * c / maxCount).dp
                        Box(
                            modifier = Modifier
                                .width(if (week) 7.dp else 4.dp)
                                .height(h)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (c > 0) Color(0xFF30CF79) else Color(0xFFEDEDED))
                        )
                    }
                }
            }
        }
    }
}

/** 搜索条预览：日间白底 / 夜间深底。 */
@Composable
private fun SearchPreviewCard(night: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(if (night) Color(0xFF1F1F1F) else Color.White)
            .border(1.dp, if (night) Color(0xFF2E2E2E) else Color(0xFFF0F0F0), shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.flomo_ic_lucide_search),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = if (night) Color(0xFFBDBDBD) else Color(0xFF9D9D9D)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = R.string.widget_preview_search_hint.string,
            fontSize = 13.sp,
            color = if (night) Color(0xFFBDBDBD) else Color(0xFF9D9D9D)
        )
    }
}

/** 置顶预览：大/小两种卡片。 */
@Composable
private fun TopPreviewCard(big: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color.White)
            .border(1.dp, Color(0xFFF0F0F0), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = R.string.widget_preview_top_label.string,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF30CF79)
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = R.string.widget_preview_date.string,
                fontSize = 11.sp,
                color = Color(0xFFC4C4C4)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = R.string.widget_preview_quote.string,
            fontSize = 13.sp,
            lineHeight = 21.sp,
            color = Color(0xFF6B6B6B),
            maxLines = if (big) 3 else 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
