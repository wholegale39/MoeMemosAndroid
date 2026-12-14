package me.mudkip.moememos.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** 一个 tab 的展示数据。 */
data class FlomoTabItem(
    val label: String,
    val icon: ImageVector,
)

/**
 * flomo 首页顶部的横向胶囊 tab 栏。
 *
 * 参数来自 `fragment_main.xml` 里的 AppBarLayout → HorizontalScrollView：
 *
 * | 元素 | 实测值 |
 * |---|---|
 * | 栏高 | 64dp（上下各 12dp padding，内容区 40dp） |
 * | 胶囊 | 40dp 高、左右 padding 16dp |
 * | 胶囊背景 | `drawable/bg_bgs_radius_large` = solid `white100` + corners `cornerRadiusLarge` |
 * | 圆角 | **12dp**（不是半圆，这是最容易看错的地方） |
 * | 图标 | 16dp，与文字间距 6dp |
 * | 文字 | 14sp（`dimen/fontMedium`），颜色 `textRegular` = gray20 #2E2E2E |
 * | 间距 | 首个 marginStart 6dp / 后续 8dp |
 *
 * 选中态不换文字颜色，只把白底圆角块铺上去——页面底是 #F9F9F9，
 * 白块在灰底上自然浮起，这是 flomo 很关键的一处「安静」。
 */
@Composable
fun FlomoTabBar(
    tabs: List<FlomoTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .height(64.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        navigationIcon?.invoke()

        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState())
                .padding(start = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, tab ->
                FlomoTabCapsule(
                    item = tab,
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    leadingSpacing = if (index == 0) 0.dp else 6.dp
                )
            }
        }

        actions?.let { Row(verticalAlignment = Alignment.CenterVertically, content = it) }
    }
}

@Composable
private fun FlomoTabCapsule(
    item: FlomoTabItem,
    selected: Boolean,
    onClick: () -> Unit,
    leadingSpacing: androidx.compose.ui.unit.Dp,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .padding(start = leadingSpacing)
            .height(40.dp)
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.surface else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
