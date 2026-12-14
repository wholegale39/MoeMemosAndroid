package me.mudkip.moememos.ui.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DrawerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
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
 * | 前置图标 | `tagLeftImage` 16dp + `tag_icon` 的 `#`（设了 emoji 图标时换成 emoji） |
 * | 文字 | 16sp（`dimen/fontMenu`）、`font_gray_dark` #323232、左边距 10dp |
 * | 右侧 | `btn_expand` 28×32 的 `ic_setting_arrow` + `btn_more` 28×32 的「…」，右外边距 6dp |
 *
 * 「…」弹出的是 flomo 的标签操作浮层（置顶标签 / 编辑名称和图标 / 移动到… / 删除标签）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TagDrawerItem(
    tag: String,
    selected: Boolean,
    memosNavController: NavHostController,
    drawerState: DrawerState? = null,
    emoji: String? = null,
    pinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onMove: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val segments = tag.split("/")
    val depth = (segments.size - 1).coerceAtLeast(0)
    val displayName = segments.last()
    var showMenu by remember { mutableStateOf(false) }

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
                onLongClick = { showMenu = true }
            )
            .padding(start = (8 + depth * 14).dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (emoji.isNullOrBlank()) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_symbol_tag),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (selected) DrawerTagSelected else DrawerTagColor
            )
        } else {
            Box(
                modifier = Modifier.size(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = emoji, fontSize = 13.sp, maxLines = 1)
            }
        }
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
        Box(
            modifier = Modifier
                .size(width = 28.dp, height = 32.dp)
                .clickable { showMenu = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_ellipsis_16),
                contentDescription = R.string.more.string,
                modifier = Modifier.size(16.dp),
                tint = DrawerTagHint
            )
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                modifier = Modifier
                    .width(216.dp)
                    .clip(RoundedCornerShape(14.dp)),
                containerColor = Color.White,
                shape = RoundedCornerShape(14.dp),
            ) {
                onTogglePin?.let { toggle ->
                    TagMenuRow(
                        icon = Icons.Outlined.PushPin,
                        label = if (pinned) R.string.tag_menu_unpin.string else R.string.tag_menu_pin.string,
                    ) {
                        showMenu = false
                        toggle()
                    }
                }
                onRename?.let { rename ->
                    TagMenuRow(
                        icon = Icons.Outlined.DriveFileRenameOutline,
                        label = R.string.tag_menu_edit.string,
                    ) {
                        showMenu = false
                        rename()
                    }
                }
                onMove?.let { move ->
                    TagMenuRow(
                        icon = Icons.Outlined.Label,
                        label = R.string.tag_menu_move.string,
                    ) {
                        showMenu = false
                        move()
                    }
                }
                if (onDelete != null) {
                    HorizontalDivider(color = Color(0xFFF0F0F0))
                    TagMenuRow(
                        icon = Icons.Outlined.Delete,
                        label = R.string.tag_menu_delete.string,
                        tint = DrawerTagDanger,
                    ) {
                        showMenu = false
                        onDelete()
                    }
                }
            }
        }
    }
}

/** 标签操作浮层里的一行：图标 18dp + 15sp 文字，行高 44dp。 */
@Composable
private fun TagMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color = Color(0xFF323232),
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = tint
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            fontSize = 15.sp,
            color = tint,
        )
    }
}

/** `color/font_gray_dark` = #323232。 */
private val DrawerTagColor = Color(0xFF323232)

/** `color/fontHint` = #9D9D9D。 */
private val DrawerTagHint = Color(0xFF9D9D9D)

/** `color/flomo_green` = #30CF79。 */
private val DrawerTagSelected = Color(0xFF30CF79)

/** `color/flomo_red` = #E47571。 */
private val DrawerTagDanger = Color(0xFFE47571)
