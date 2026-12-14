package me.mudkip.moememos.ui.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.ui.page.common.RouteName
import java.net.URLEncoder

/**
 * SideDrawer 里的标签行。
 *
 * 原来每行都是 NavigationDrawerItem + Tag 图标 + 右侧一块 pill 选中底，
 * 视觉重量和主菜单一样，标签多了整列就糊成一片。flomo 的做法是纯文字
 * `# 读书`：15sp、40dp 行高、按层级缩进，只有颜色区分选中。
 * 支持 "读书/小说" 这种嵌套标签，层级靠左内边距表达。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TagDrawerItem(
    tag: String,
    selected: Boolean,
    memosNavController: NavHostController,
    drawerState: DrawerState? = null,
    onLongClick: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val segments = tag.split("/")
    val depth = (segments.size - 1).coerceAtLeast(0)
    val displayName = segments.last()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .combinedClickable(
                onClick = {
                    scope.launch {
                        memosNavController.navigate("${RouteName.TAG}/${URLEncoder.encode(tag, "UTF-8")}") {
                            launchSingleTop = true
                            restoreState = true
                        }
                        drawerState?.close()
                    }
                },
                onLongClick = onLongClick
            )
            .padding(start = (20 + depth * 14).dp, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // flomo 的 `layout/view_tag_drawer_item`：16dp 的 `#` 图标
        // （`drawable/ic_symbol_tag`）+ 14sp 粗体文字，不是「# 文字」这样拼一串。
        Icon(
            painter = painterResource(R.drawable.flomo_ic_symbol_tag),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = displayName,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
