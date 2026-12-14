package me.mudkip.moememos.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
 * 关键差异：flomo 这条顶栏**没有标题文字**。页面身份靠下面的胶囊栏和列表本身表达，
 * 所以之前的「MoeMemos / 搜索框」那种标题行是不存在的。
 *
 * 图标全部来自 APK 里还原出的原始矢量资源（`res/drawable/flomo_*`），
 * 不是用 Material 图标近似替代。
 */
@Composable
fun FlomoHomeTopBar(
    onMenuClick: (() -> Unit)?,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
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
