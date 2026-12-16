package me.mudkip.moememos.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * 首页顶部的一枚功能入口。图标全部来自 flomo APK 里还原出的原始矢量：
 * `ic_scroll_insight` / `ic_scroll_review` / `icon_random_walk`。
 */
data class FlomoFeatureEntry(
    val label: String,
    @DrawableRes val iconRes: Int,
    val showDot: Boolean = false,
)

/**
 * flomo 首页顶部的功能入口栏。
 *
 * 之前这里被我做成了「全部 / 图片 / 链接 / 无标签」的筛选 tab，是错的：
 * `fragment_main.xml` 里这排胶囊是 **4 个并列的功能入口**，id 分别是
 * `appBarInsightLayout` / `appBarReviewLayout` / `appBarRandomWalkLayout`
 * （外加一个会员入口 `freeMembershipRedDot`），每一个都能点进各自页面。
 *
 * 实测参数：
 *
 * | 元素 | 值 |
 * |---|---|
 * | 栏高 | 64dp（`HorizontalScrollView` 的 layout_height） |
 * | 胶囊背景 | `drawable/bg_bgs_radius_large` = solid `white100` + `cornerRadiusLarge` |
 * | 圆角 | **12dp** |
 * | 胶囊高度 | 40dp（64dp 减去上下各 12dp） |
 * | 左右内边距 | `paddingHorizontal=16dp` |
 * | 图标 | 16×16dp，与文字间距 `marginStart=6dp` |
 * | 文字 | 14sp（`dimen/fontMedium`），`textRegular` = gray20 #2E2E2E |
 * | 胶囊间距 | 首个 `marginStart=6dp`，其余 8dp |
 * | 红点 | 6dp 圆、`marginStart=4dp`、`marginTop=-4dp`、`drawable/bg_insight_red_dot` |
 *
 * 注意所有胶囊都是白底，没有「选中态」——它们不是 tab，是入口。
 */
@Composable
fun FlomoFeatureBar(
    entries: List<FlomoFeatureEntry>,
    onEntryClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .height(FlomoFeatureBarHeight)
            .horizontalScroll(rememberScrollState())
            // 5.7.0 真机实测：胶囊白色可见高度 126px = 36dp（栏高 64dp，上下各留 14dp）
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        entries.forEachIndexed { index, entry ->
            FlomoFeaturePill(
                entry = entry,
                onClick = { onEntryClick(index) },
                // 真机首枚胶囊白底从 x=42px（12dp）开始，后续胶囊间距 28px（8dp）
                startSpacing = if (index == 0) 12.dp else 8.dp
            )
        }
        // 右端留一点气口，最后一个胶囊不贴屏幕边
        Spacer(modifier = Modifier.width(6.dp))
    }
}

/** `HorizontalScrollView` 的 `layout_height=64dp`。 */
val FlomoFeatureBarHeight = 64.dp

/** flomo 的红点色 `color/flomo_red` = #E47571。 */
private val FlomoRedDot = Color(0xFFE47571)

@Composable
private fun FlomoFeaturePill(
    entry: FlomoFeatureEntry,
    onClick: () -> Unit,
    startSpacing: androidx.compose.ui.unit.Dp,
) {
    Row(
        modifier = Modifier
            .padding(start = startSpacing)
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(entry.iconRes),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = entry.label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (entry.showDot) {
            // 右上角那个 6dp 小红点，flomo 用它提示「有新洞察 / 今天还没回顾」
            Box(
                modifier = Modifier
                    .padding(start = 4.dp)
                    .offset(y = (-4).dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(FlomoRedDot)
            )
        }
    }
}
