package me.mudkip.moememos.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.mudkip.moememos.R

/**
 * flomo 首页顶栏。实测自 `layout/activity_main`：
 *
 * | 元素 | 实测值 |
 * |---|---|
 * | 栏高 | **48dp**（不是 M3 的 64dp TopAppBar） |
 * | 左侧 `icon_menu` | ImageView 36×48dp |
 * | 右侧 `ic_lucide_search` | 36dp，`layout_marginRight=4dp` |
 * | 背景 | 与页面同色，elevation 0 |
 *
 * 标题是**品牌词 + 下拉箭头**（`flomo ⌄`），点开是工作区/账号切换，
 * 不是普通标题文字，所以字号小、粗体、和箭头挨得很近。
 *
 * 图标全部来自 APK 里还原出的原始矢量资源（`res/drawable/flomo_*`），
 * 不是用 Material 图标近似替代。
 */
@Composable
fun FlomoHomeTopBar(
    onMenuClick: (() -> Unit)?,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    onTitleClick: (() -> Unit)? = null,
    // flomo 点标题（memos ⌄）弹下拉菜单：排序方式 / 笔记来源。dismiss 用来关菜单。
    titleMenu: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    var titleMenuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .height(FlomoHomeTopBarHeight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onMenuClick != null) {
            // 36×48 的点击区、16dp 的图形——flomo 的 ImageView 就是这两个数，
            // 不是 48dp 圆形 IconButton（那会在标题行左端压出一大块留白）。
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(48.dp)
                    .clickable(onClick = onMenuClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_icon_menu),
                    contentDescription = stringResource(R.string.menu),
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Box(modifier = Modifier.width(FlomoHomeTopBarSideInset))
        }

        if (title != null) {
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = onTitleClick != null || titleMenu != null) {
                            if (titleMenu != null) {
                                titleMenuExpanded = true
                            } else {
                                onTitleClick?.invoke()
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (onTitleClick != null || titleMenu != null) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            painter = painterResource(R.drawable.flomo_ic_chevron_down),
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (titleMenu != null) {
                    DropdownMenu(
                        expanded = titleMenuExpanded,
                        onDismissRequest = { titleMenuExpanded = false },
                        modifier = Modifier
                            .width(272.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        containerColor = Color.White,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        titleMenu { titleMenuExpanded = false }
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f))

        actions?.invoke(this)

        Box(
            modifier = Modifier
                .width(36.dp)
                .height(48.dp)
                .padding(end = 4.dp)
                .clickable(onClick = onSearchClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_lucide_search),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** `layout_height=48dp`，见 `activity_main` 的顶栏 RelativeLayout。 */
val FlomoHomeTopBarHeight = 48.dp

/** 没有汉堡时（比如子页面）左侧留白，与 36dp 图标位对齐。 */
private val FlomoHomeTopBarSideInset = 36.dp
