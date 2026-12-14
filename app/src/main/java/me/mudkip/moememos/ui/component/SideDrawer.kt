package me.mudkip.moememos.ui.component

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.data.model.DailyUsageStat
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.page.common.LocalRootNavController
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.viewmodel.LocalMemos
import me.mudkip.moememos.viewmodel.LocalUserState
import me.mudkip.moememos.widget.MoeMemosGlanceWidgetReceiver
import java.net.URLEncoder
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * flomo 侧边栏。
 *
 * 对照 flomo 5.7.0 的 `activity_main` 抽屉实测（从截图上量出来的相对关系）：
 *
 * | 区块 | 结构 |
 * |---|---|
 * | 顶部 | 用户名 20sp 粗体 + 「⚡升级 PRO」小徽章，右侧铃铛 + 六边形两个 20dp 图标 |
 * | 统计 | 三列：笔记 / 标签 / 天，数字 26sp 粗体、标签 12sp 灰 |
 * | 贡献图 | 15 列 × 7 行小方块，今天那格描绿边，下面一行灰色月份 |
 * | 主菜单 | 「全部笔记」是**整条绿色实心胶囊**（白字白图标 + 右侧箭头），其余是图标 + 文字行 |
 * | 其他 | 灰色「添加小部件」横幅（带 ×）、「置顶标签」分组、标签行 |
 *
 * 之前那版是 M3 NavigationDrawerItem 一列排下去 + 头像 + 周几标签的热力图，
 * 和 flomo 的视觉重心完全不同：flomo 抽屉的第一眼是那三个大数字。
 */
@Composable
fun SideDrawer(
    memosNavController: NavHostController,
    drawerState: DrawerState? = null
) {
    var tagToManage by remember { mutableStateOf<String?>(null) }
    var widgetBannerVisible by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val memosViewModel = LocalMemos.current
    val userStateViewModel = LocalUserState.current
    val currentAccount by userStateViewModel.currentAccount.collectAsState()
    val hasExplore = currentAccount !is Account.Local
    val rootNavController = LocalRootNavController.current
    val currentUser = userStateViewModel.currentUser
    val navBackStackEntry by memosNavController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val recordedDays = remember(currentUser, LocalDate.now()) {
        currentUser?.let {
            ChronoUnit.DAYS.between(
                it.startDate.atZone(OffsetDateTime.now().offset).toLocalDate(),
                LocalDate.now()
            ).toInt() + 1
        } ?: 0
    }

    fun navigate(route: String) {
        scope.launch {
            drawerState?.close()
            memosNavController.navigate(route) {
                launchSingleTop = true
                restoreState = true
            }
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

    fun pinWidget() {
        val manager = AppWidgetManager.getInstance(context)
        val receiver = ComponentName(context, MoeMemosGlanceWidgetReceiver::class.java)
        val supported = manager.isRequestPinAppWidgetSupported
        if (!supported) {
            Toast.makeText(context, R.string.drawer_add_widget_done.string, Toast.LENGTH_SHORT).show()
            return
        }
        val requested = manager.requestPinAppWidget(receiver, null, null)
        if (requested) widgetBannerVisible = false
    }

    LazyColumn(modifier = Modifier.fillMaxHeight()) {
        item {
            DrawerHeader(
                name = currentUser?.name.orEmpty().ifBlank { R.string.moe_memos.string },
                onBellClick = { navigateRoot(RouteName.SETTINGS) },
                onAppearanceClick = { navigateRoot(RouteName.SETTINGS) },
            )
        }

        item {
            DrawerStats(
                memos = memosViewModel.memos.count(),
                tags = memosViewModel.tags.count(),
                days = recordedDays,
            )
        }

        item {
            DrawerHeatmap(
                days = memosViewModel.matrix,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
            )
        }

        item { Spacer(modifier = Modifier.height(18.dp)) }

        item {
            DrawerPrimaryItem(
                label = R.string.drawer_all_memos.string,
                iconRes = R.drawable.flomo_ic_drawer_grid,
                selected = currentRoute == RouteName.MEMOS,
                onClick = { navigate(RouteName.MEMOS) }
            )
        }
        // 微信输入：本站没有微信通道，先不放一个点了没反应的入口。
        item {
            DrawerPrimaryItem(
                label = R.string.daily_review.string,
                iconRes = R.drawable.flomo_icon_review,
                selected = currentRoute == RouteName.DAILY_REVIEW,
                onClick = { navigate(RouteName.DAILY_REVIEW) }
            )
        }
        item {
            DrawerPrimaryItem(
                label = R.string.insight_title.string,
                iconRes = R.drawable.flomo_ic_drawer_insight,
                selected = currentRoute == RouteName.AI_INSIGHT,
                onClick = { navigate(RouteName.AI_INSIGHT) }
            )
        }
        item {
            DrawerPrimaryItem(
                label = R.string.drawer_ai_agent.string,
                iconRes = R.drawable.flomo_icon_ai_agent,
                badge = R.string.beta_tag.string,
                selected = currentRoute == RouteName.SEARCH,
                onClick = { navigate(RouteName.SEARCH) }
            )
        }
        item {
            DrawerPrimaryItem(
                label = R.string.random_walk.string,
                iconRes = R.drawable.flomo_icon_random_walk,
                selected = currentRoute == RouteName.RANDOM_WALK,
                onClick = { navigate(RouteName.RANDOM_WALK) }
            )
        }

        if (widgetBannerVisible) {
            item {
                WidgetBanner(
                    onClick = { pinWidget() },
                    onDismiss = { widgetBannerVisible = false },
                )
            }
        }

        item { DrawerSectionLabel(R.string.drawer_pinned_tags.string) }

        memosViewModel.tags.take(6).toList().forEach { tag ->
            item {
                TagDrawerItem(
                    tag = tag,
                    selected = false,
                    memosNavController = memosNavController,
                    drawerState = drawerState,
                    onLongClick = { tagToManage = tag }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
        item { DrawerSectionLabel(R.string.drawer_more.string) }

        // flomo 抽屉里没有这些，但本站要靠它们进到其余功能，收进「更多」里降权处理。
        val moreEntries = buildList {
            if (hasExplore) add(R.string.explore.string to RouteName.EXPLORE)
            add(R.string.resources.string to RouteName.RESOURCE)
            add(R.string.archived.string to RouteName.ARCHIVED)
            add(R.string.stats.string to RouteName.STATS)
            add(R.string.memo_graph.string to RouteName.MEMO_GRAPH)
            add(R.string.archive_browse.string to RouteName.ARCHIVE_BROWSE)
            add(R.string.trash.string to RouteName.TRASH)
            add(R.string.settings.string to RouteName.SETTINGS)
        }
        moreEntries.forEach { (label, route) ->
            item {
                DrawerSecondaryItem(
                    label = label,
                    onClick = {
                        if (route == RouteName.EXPLORE || route == RouteName.ARCHIVED) {
                            navigate(route)
                        } else {
                            navigateRoot(route)
                        }
                    }
                )
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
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
    }
}

/** 用户名 + PRO 徽章 + 右上角两个图标。flomo 这里没有头像。 */
@Composable
private fun DrawerHeader(
    name: String,
    onBellClick: () -> Unit,
    onAppearanceClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, top = 28.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(8.dp))
        ProBadge()
        Spacer(modifier = Modifier.weight(1f))
        DrawerIconButton(R.drawable.flomo_ic_bell, R.string.daily_review.string, onBellClick)
        Spacer(modifier = Modifier.width(4.dp))
        DrawerIconButton(R.drawable.flomo_ic_hexagon, R.string.settings.string, onAppearanceClick)
    }
}

@Composable
private fun ProBadge() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFFFDF0E5))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "⚡", fontSize = 9.sp)
        Spacer(modifier = Modifier.width(2.dp))
        Text(
            text = R.string.upgrade_pro.string,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFFC87B33)
        )
    }
}

@Composable
private fun DrawerIconButton(@DrawableRes iconRes: Int, contentDescription: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** 三列统计：数字 26sp 粗体、标签 12sp 灰。 */
@Composable
private fun DrawerStats(memos: Int, tags: Int, days: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 22.dp)
    ) {
        listOf(
            memos.toString() to R.string.drawer_stat_memos.string,
            tags.toString() to R.string.drawer_stat_tags.string,
            days.toString() to R.string.drawer_stat_days.string,
        ).forEach { (value, label) ->
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * 贡献图。flomo 的方块比 GitHub 的小一号、间距更松，今天那格是**绿描边空心**，
 * 所以「今天」在任何时候都能被认出来，不依赖当天有没有记录。
 */
@Composable
private fun DrawerHeatmap(
    days: List<DailyUsageStat>,
    modifier: Modifier = Modifier,
    weeks: Int = 15,
) {
    val today = LocalDate.now()
    val firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val thisWeekStart = today.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
    val gridStart = thisWeekStart.minusWeeks((weeks - 1).toLong())
    val counts = remember(days) { days.associate { it.date to it.count } }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val gap = 3.dp
        val cell = (maxWidth - gap * (weeks - 1)) / weeks
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (week in 0 until weeks) {
                    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        for (dayIndex in 0 until 7) {
                            val date = gridStart.plusDays((week * 7 + dayIndex).toLong())
                            HeatCell(
                                size = cell,
                                count = if (date.isAfter(today)) null else counts[date] ?: 0,
                                isToday = date == today,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            // 月份只标在「换月的那一周」，用 offset 摆位，避免窄格子把「12月」截断
            Box(modifier = Modifier.fillMaxWidth().height(16.dp)) {
                for (week in 0 until weeks) {
                    val weekDate = gridStart.plusDays((week * 7).toLong())
                    val previous = gridStart.plusDays(((week - 1) * 7).toLong())
                    if (week == 0 || weekDate.monthValue != previous.monthValue) {
                        Text(
                            text = "${weekDate.monthValue}月",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.offset(x = (cell + gap) * week),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatCell(size: androidx.compose.ui.unit.Dp, count: Int?, isToday: Boolean) {
    val shape = RoundedCornerShape(2.dp)
    val background = when {
        count == null -> Color.Transparent
        count == 0 -> Color(0xFFEDEDED)
        count == 1 -> Color(0xFFB7EFC5)
        count == 2 -> Color(0xFF6FD68A)
        count in 3..4 -> Color(0xFF30CF79)
        else -> Color(0xFF1E9E55)
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(background)
            .then(
                if (isToday) Modifier.border(1.dp, Color(0xFF30CF79), shape) else Modifier
            )
    )
}

/** 主菜单行：44dp 高、16dp 图标、15sp 文字；选中态是整条绿色实心胶囊。 */
@Composable
private fun DrawerPrimaryItem(
    label: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    @DrawableRes iconRes: Int? = null,
    badge: String? = null,
) {
    val pillShape = RoundedCornerShape(10.dp)
    val contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .height(44.dp)
            .clip(pillShape)
            .background(if (selected) Color(0xFF30CF79) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = contentColor
            )
        } else {
            Spacer(modifier = Modifier.size(16.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (badge != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = badge,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (selected) Color(0x33FFFFFF)
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        if (selected) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_arrow_right),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = Color.White
            )
        }
    }
}

/** 「添加小部件」灰色横幅。 */
@Composable
private fun WidgetBanner(onClick: () -> Unit, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF2F2F2))
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.flomo_ic_widget_phone),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = R.string.drawer_add_widget.string,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_lucide_x),
                contentDescription = R.string.cancel.string,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 4.dp)
    )
}

/** 「更多」里的次级入口：矮一行、弱一档，不跟主菜单抢注意力。 */
@Composable
private fun DrawerSecondaryItem(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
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
