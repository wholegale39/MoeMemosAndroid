package me.mudkip.moememos.ui.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.page.common.RouteName
import java.net.URLEncoder

/**
 * 抽屉里的标签行，照 `layout/view_tag_drawer_item.xml` 还原：
 *
 * | 元素 | 实测 |
 * |---|---|
 * | 行内边距 | 左 8dp、上/下 10dp（`tagTextLayout`），右侧留 60dp 给动作区 |
 * | 前置图标 | `tagLeftImage` 16dp + `tag_icon` 的 `#` |
 * | 文字 | 16sp（`dimen/fontMenu`）、`font_gray_dark` #323232、左边距 10dp |
 * | 右侧 | `btn_expand` 28×32 的 `ic_setting_arrow` + `btn_more` 28×32 的「…」，右外边距 6dp |
 *
 * 之前这行只有「# + 文字」，没有右侧那两枚按钮 —— 截图里每条标签末尾都有，
 * 少了它们整列看着比 flomo「短一截」。支持 "读书/小说" 这种嵌套标签，层级靠左内边距表达。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TagDrawerItem(
    tag: String,
    selected: Boolean,
    memosNavController: NavHostController,
    drawerState: DrawerState? = null,
    onLongClick: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val segments = tag.split("/")
    val depth = (segments.size - 1).coerceAtLeast(0)
    val displayName = segments.last()

    fun openTag() {
        scope.launch {
            memosNavController.navigate("${RouteName.TAG}/${URLEncoder.encode(tag, "UTF-8")}") {
                launchSingleTop = true
                restoreState = true
            }
            drawerState?.close()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                onClick = ::openTag,
                onLongClick = onLongClick
            )
            .padding(start = (8 + depth * 14).dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.flomo_ic_symbol_tag),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = if (selected) DrawerTagSelected else DrawerTagColor
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = displayName,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) DrawerTagSelected else DrawerTagColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(width = 28.dp, height = 32.dp)
                .clickable(onClick = ::openTag),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_arrow_right),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = DrawerTagHint
            )
        }
        if (onMoreClick != null) {
            Box(
                modifier = Modifier
                    .size(width = 28.dp, height = 32.dp)
                    .clickable(onClick = onMoreClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_ellipsis_16),
                    contentDescription = R.string.more.string,
                    modifier = Modifier.size(16.dp),
                    tint = DrawerTagHint
                )
            }
        }
    }
}

/** `color/font_gray_dark` = #323232。 */
private val DrawerTagColor = Color(0xFF323232)

/** `color/fontHint` = #9D9D9D。 */
private val DrawerTagHint = Color(0xFF9D9D9D)

/** `color/flomo_green` = #30CF79。 */
private val DrawerTagSelected = Color(0xFF30CF79)
