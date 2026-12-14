package me.mudkip.moememos.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.page.common.LocalRootNavController
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.viewmodel.LocalMemos
import me.mudkip.moememos.viewmodel.LocalUserState
import java.net.URLEncoder
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * flomo 侧边栏。
 *
 * 原来的实现是 M3 的 `NavigationDrawerItem` 一列排下去：每项 56dp 高、24dp 图标、
 * 选中态一整块 pill 底色——像设置页。flomo 的侧边栏正相反，是**纯文字**的：
 * 对应它 `layout/item_menu_card`（minHeight 40dp、padding 12/8、主文字 14sp、
 * 自带图标位 `visibility=gone`）。标签也是 `# 读书` 这样的文字，不是图标行。
 *
 * 所以这里整体换成「头像 + 一行统计 + 纯文字菜单 + 标签」。
 */
@Composable
fun SideDrawer(
    memosNavController: NavHostController,
    drawerState: DrawerState? = null
) {
    val weekDays = remember {
        val day = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        List(DayOfWeek.entries.size) { index ->
            day.plus(index.toLong()).getDisplayName(TextStyle.SHORT, Locale.getDefault())
        }
    }
    var showHeatMap by remember {
        mutableStateOf(false)
    }
    var tagToManage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val memosViewModel = LocalMemos.current
    val userStateViewModel = LocalUserState.current
    val currentAccount by userStateViewModel.currentAccount.collectAsState()
    val hasExplore = currentAccount !is Account.Local
    val rootNavController = LocalRootNavController.current
    val navBackStackEntry by memosNavController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentUser = userStateViewModel.currentUser

    val recordedDays = remember(currentUser, LocalDate.now()) {
        currentUser?.let {
            ChronoUnit.DAYS.between(
                it.startDate.atZone(OffsetDateTime.now().offset).toLocalDate(),
                LocalDate.now()
            ).toInt() + 1
        } ?: 0
    }

    fun isSelected(route: String): Boolean {
        return currentDestination?.hierarchy?.any { it.route == route } == true
    }

    fun isTagSelected(tag: String): Boolean {
        if (!isSelected("${RouteName.TAG}/{tag}")) return false

        val currentTag = navBackStackEntry?.arguments?.getString("tag")
        val encodedTag = URLEncoder.encode(tag, "UTF-8")
        return currentTag == tag || currentTag == encodedTag
    }

    fun navigate(route: String) {
        scope.launch {
            memosNavController.navigate(route) {
                launchSingleTop = true
                restoreState = true
            }
            drawerState?.close()
        }
    }

    fun navigateRoot(route: String) {
        scope.launch {
            drawerState?.close()
            rootNavController.navigate(route) {
                launchSingleTop = true
            }
        }
    }

    LazyColumn(modifier = Modifier.fillMaxHeight()) {
        item {
            DrawerHeader(
                name = currentUser?.name.orEmpty(),
                avatarUrl = currentUser?.avatarUrl,
                subtitle = if (recordedDays > 0) {
                    "已记录 ${memosViewModel.memos.count()} 条 · 第 $recordedDays 天"
                } else {
                    "已记录 ${memosViewModel.memos.count()} 条"
                }
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(weekDays[0],
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline)
                    Text(weekDays[3],
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline)
                    Text(weekDays[6],
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline)
                }
                if (showHeatMap) {
                    Heatmap()
                }
            }
        }

        item { DrawerDivider() }

        item {
            FlomoDrawerItem(
                label = R.string.memos.string,
                iconRes = R.drawable.flomo_ic_lucide_pencil,
                selected = isSelected(RouteName.MEMOS),
                onClick = { navigate(RouteName.MEMOS) }
            )
        }
        if (hasExplore) {
            item {
                FlomoDrawerItem(
                    label = R.string.explore.string,
                    iconRes = R.drawable.flomo_ic_lucide_search,
                    selected = isSelected(RouteName.EXPLORE),
                    onClick = { navigate(RouteName.EXPLORE) }
                )
            }
        }
        item {
            FlomoDrawerItem(
                label = R.string.resources.string,
                iconRes = R.drawable.flomo_icon_search_image,
                selected = false,
                onClick = { navigateRoot(RouteName.RESOURCE) }
            )
        }
        item {
            FlomoDrawerItem(
                label = R.string.archived.string,
                iconRes = R.drawable.flomo_ic_common_save,
                selected = isSelected(RouteName.ARCHIVED),
                onClick = { navigate(RouteName.ARCHIVED) }
            )
        }
        item {
            FlomoDrawerItem(
                label = R.string.daily_review.string,
                iconRes = R.drawable.flomo_icon_review,
                selected = isSelected(RouteName.DAILY_REVIEW),
                onClick = { navigate(RouteName.DAILY_REVIEW) }
            )
        }
        item {
            FlomoDrawerItem(
                label = R.string.stats.string,
                iconRes = R.drawable.flomo_ic_setting_stat,
                selected = isSelected(RouteName.STATS),
                onClick = { navigateRoot(RouteName.STATS) }
            )
        }
        item {
            FlomoDrawerItem(
                label = R.string.archive_browse.string,
                iconRes = R.drawable.flomo_ic_arrow_right,
                selected = isSelected(RouteName.ARCHIVE_BROWSE),
                onClick = { navigateRoot(RouteName.ARCHIVE_BROWSE) }
            )
        }
        item {
            FlomoDrawerItem(
                label = R.string.memo_graph.string,
                iconRes = R.drawable.flomo_icon_cognitive_map,
                selected = isSelected(RouteName.MEMO_GRAPH),
                onClick = { navigateRoot(RouteName.MEMO_GRAPH) }
            )
        }
        item {
            FlomoDrawerItem(
                label = R.string.trash.string,
                iconRes = R.drawable.flomo_ic_lucide_trash_2,
                selected = isSelected(RouteName.TRASH),
                onClick = { navigateRoot(RouteName.TRASH) }
            )
        }

        item { DrawerSectionLabel(R.string.tags.string) }

        memosViewModel.tags.toList().forEach { tag ->
            item {
                TagDrawerItem(
                    tag = tag,
                    selected = isTagSelected(tag),
                    memosNavController = memosNavController,
                    drawerState = drawerState,
                    onLongClick = { tagToManage = tag }
                )
            }
        }

        item { DrawerDivider() }

        item {
            FlomoDrawerItem(
                label = R.string.settings.string,
                iconRes = R.drawable.flomo_ic_setting_setting,
                selected = false,
                onClick = { navigateRoot(RouteName.SETTINGS) }
            )
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    tagToManage?.let { tag ->
        TagManageDialog(
            tag = tag,
            onRename = { newName ->
                scope.launch {
                    memosViewModel.renameTag(tag, newName)
                    tagToManage = null
                }
            },
            onRemove = {
                scope.launch {
                    memosViewModel.removeTag(tag)
                    tagToManage = null
                }
            },
            onDismiss = { tagToManage = null }
        )
    }

    LaunchedEffect(Unit) {
        memosViewModel.loadTags()
        delay(0)
        showHeatMap = true
    }
}

/**
 * 头像 + 昵称 + 一行灰色的统计。flomo 侧边栏顶部就是这两行，
 * 没有大标题也没有卡片。
 */
@Composable
private fun DrawerHeader(
    name: String,
    avatarUrl: String?,
    subtitle: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, top = 28.dp, end = 20.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val avatarShape = CircleShape
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = null,
                modifier = Modifier
                    .size(44.dp)
                    .clip(avatarShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(avatarShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = name.take(1).ifBlank { "M" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            val fallbackName = R.string.moe_memos.string
            Text(
                text = name.ifBlank { fallbackName },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 侧边栏菜单行。实测自 `layout/view_main_drawer_header`：
 *
 * | 元素 | 实测值 |
 * |---|---|
 * | 图标 | ImageView **16dp**（`src=icon_review` / `ic_drawer_insight` / `icon_cognitive_map` …） |
 * | 文字 | `dimen/fontMenu` = **14sp**、粗体（`DinBoldTextView`） |
 * | 行高 | 44dp（`item_menu_card` 的 minHeight 40dp + 上下各 2dp 呼吸） |
 * | 左右 | 20dp（抽屉 RecyclerView 的 paddingLeft/Right 22dp 内缩） |
 *
 * 注意：flomo 抽屉是**带图标**的（`icon_review`、`ic_drawer_insight`、`icon_chat`、
 * `icon_cognitive_map`、`icon_widget`…），之前按 `item_menu_card` 判断成「纯文字列表」
 * 是看错了布局——那个是长按菜单项，不是抽屉。这里改回图标行，
 * 图标直接用 APK 还原出的原始资产。
 */
@Composable
private fun FlomoDrawerItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    @DrawableRes iconRes: Int? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        } else {
            // 没有对应图标时留同样宽度的空位，保证文字左边缘对齐
            Spacer(modifier = Modifier.size(16.dp))
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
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

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp)
    )
}

@Composable
private fun DrawerDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
private fun TagManageDialog(
    tag: String,
    onRename: (String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember(tag) { mutableStateOf(tag) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(R.string.rename_tag.string) },
        text = {
            Column {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it.replace("#", "") },
                    singleLine = true,
                    label = { Text(R.string.tag_name.string) }
                )
                Text(
                    text = R.string.remove_tag_desc.string,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onRename(newName.trim()) },
                enabled = newName.isNotBlank() && newName.trim() != tag
            ) { Text(R.string.confirm.string) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onRemove) {
                    Text(R.string.delete.string, color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text(R.string.cancel.string) }
            }
        }
    )
}
