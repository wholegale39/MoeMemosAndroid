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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.data.model.DailyUsageStat
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.page.memos.SearchTypeFilter
import me.mudkip.moememos.ui.page.common.LocalRootNavController
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.viewmodel.LocalMemos
import me.mudkip.moememos.viewmodel.LocalUserState
import me.mudkip.moememos.widget.MoeMemosGlanceWidgetReceiver
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * flomo 侧边栏，结构完全按 `view_main_drawer.xml` + `view_main_drawer_header.xml`
 * 的实测值重建（不是照截图目测）：
 *
 * | 区块 | 实测值 |
 * |---|---|
 * | 抽屉宽 | **320dp**（`layout_width=320dp`） |
 * | 列表内边距 | 左右各 **22dp**（RecyclerView 的 padding，item 不再额外留白） |
 * | 顶部 | `user_info` 48dp 高：名字 18sp DinBold `#454545`（maxWidth 180dp）+ `common_pro_normal` 徽章 |
 * | 顶部右侧 | `icon_alarm` 36dp + `icon_setting` 36dp（padding 8dp，图标 20dp） |
 * | 统计 | `statLayout` 上 16dp、左右 8dp：26sp 粗体 + 12sp 说明，**两个都是 `#9D9D9D`** |
 * | 贡献图 | `ContributionGraphView` 左右 5dp、上 15dp、下 8dp，方块 2dp 圆角 |
 * | 菜单行 | `Drawer_Item_Layout`：padding 左右 14dp / 上下 10dp，图标 16dp，文字 16sp DinBold `#323232`（左边距 10dp） |
 * | 「全部笔记」 | 行高亮（选中态用 `color/drawer_label_selected` = 白字 + `color/flomo_green` #30CF79 底），右侧 32dp `icon_right` 可展开 |
 * | 展开项 | `drawer_memo_sub_container`：先 1dp `#E2E2E2` 竖线（左 22dp），子项再缩进 24dp：无标签 / 有图片 / 有视频 / 有语音 / 有链接 |
 * | 小部件横幅 | `bg_drawer_widget` = #0C000000 + 6dp 圆角，padding 8dp，上边距 20dp，右侧 `icon_close_svg` 24dp |
 * | BETA 标 | `bg_drawer_beta` = #949494 + 3dp 圆角、8sp 白字、高 16dp、左右 4dp |
 *
 * flomo 的「微信输入」本站没有微信通道，不放；其余每一项都能点进真实页面。
 */
@Composable
fun SideDrawer(
    memosNavController: NavHostController,
    drawerState: DrawerState? = null
) {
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

    var tagToManage by remember { mutableStateOf<String?>(null) }
    var widgetBannerVisible by remember { mutableStateOf(true) }
    var memosExpanded by remember { mutableStateOf(false) }
    var showWechatHint by remember { mutableStateOf(false) }
    var reviewedToday by remember(context) {
        mutableStateOf(FlomoReviewMarks.reviewedToday(context))
    }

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

    fun openReview() {
        FlomoReviewMarks.markReviewedToday(context)
        reviewedToday = true
        navigate(RouteName.DAILY_REVIEW)
    }

    fun pinWidget() {
        val manager = AppWidgetManager.getInstance(context)
        val receiver = ComponentName(context, MoeMemosGlanceWidgetReceiver::class.java)
        if (!manager.isRequestPinAppWidgetSupported) {
            Toast.makeText(context, R.string.drawer_add_widget_done.string, Toast.LENGTH_SHORT).show()
            return
        }
        if (manager.requestPinAppWidget(receiver, null, null)) {
            widgetBannerVisible = false
        }
    }

    // flomo 的 RecyclerView 左右各 22dp，所有条目都在这个网格里
    LazyColumn(modifier = Modifier.fillMaxHeight().padding(horizontal = 22.dp)) {
        item {
            DrawerHeader(
                name = currentUser?.name.orEmpty().ifBlank { R.string.moe_memos.string },
                onNameClick = { navigateRoot(RouteName.ACCOUNT) },
                onBellClick = { navigateRoot(RouteName.SETTINGS) },
                onSettingClick = { navigateRoot(RouteName.SETTINGS) },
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
            DrawerContribution(
                days = memosViewModel.matrix,
                modifier = Modifier.padding(start = 5.dp, end = 5.dp, top = 15.dp, bottom = 8.dp),
            )
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }

        // 「全部笔记」+ 可展开的类型子筛选
        item {
            DrawerMenuRow(
                label = R.string.drawer_all_memos.string,
                iconRes = R.drawable.flomo_ic_drawer_grid,
                selected = currentRoute == RouteName.MEMOS,
                onClick = { navigate(RouteName.MEMOS) },
                trailing = {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { memosExpanded = !memosExpanded },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.flomo_ic_arrow_right),
                            contentDescription = R.string.more.string,
                            modifier = Modifier
                                .size(14.dp)
                                .graphicsLayer { rotationZ = if (memosExpanded) 90f else 0f },
                            tint = if (currentRoute == RouteName.MEMOS) Color.White
                            else DrawerHint
                        )
                    }
                }
            )
        }

        if (memosExpanded) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp)
                        .height(1.dp)
                        .background(DrawerDivider)
                )
            }
            val subFilters = listOf(
                SearchTypeFilter.UNTAGGED to R.drawable.flomo_icon_drawer_tag_slash,
                SearchTypeFilter.IMAGE to R.drawable.flomo_icon_search_image,
                SearchTypeFilter.VIDEO to R.drawable.flomo_icon_search_video,
                SearchTypeFilter.AUDIO to R.drawable.flomo_icon_search_audio,
                SearchTypeFilter.LINK to R.drawable.flomo_icon_search_link,
            )
            items(subFilters.size) { index ->
                val (filter, icon) = subFilters[index]
                DrawerMenuRow(
                    label = filter.labelRes.string,
                    iconRes = icon,
                    indent = 24.dp,
                    onClick = {
                        memosExpanded = false
                        navigate("${RouteName.SEARCH}?type=${filter.name}")
                    }
                )
            }
        }

        // flomo 截图里这一行在「全部笔记」下面。5.7.0 的 XML 已经把它删了，
        // 但本站在 Manifest 里注册了 text/plain 的 SEND，微信「分享 → MoeMemos」是真能用的，
        // 所以保留这个入口，点开说明真实路径，而不是摆一个点不动的图标。
        item {
            DrawerMenuRow(
                label = R.string.drawer_wechat_input.string,
                iconRes = R.drawable.flomo_icon_chat,
                onClick = {
                    scope.launch { drawerState?.close() }
                    showWechatHint = true
                }
            )
        }

        item {
            DrawerMenuRow(
                label = R.string.daily_review.string,
                iconRes = R.drawable.flomo_icon_review,
                dot = !reviewedToday,
                onClick = { openReview() }
            )
        }
        item {
            DrawerMenuRow(
                label = R.string.insight_title.string,
                iconRes = R.drawable.flomo_ic_drawer_insight,
                onClick = { navigate(RouteName.AI_INSIGHT) }
            )
        }
        item {
            DrawerMenuRow(
                label = R.string.drawer_ai_agent.string,
                iconRes = R.drawable.flomo_icon_ai_agent,
                badge = R.string.beta_tag.string,
                onClick = { navigate(RouteName.SEARCH) }
            )
        }
        item {
            DrawerMenuRow(
                label = R.string.random_walk.string,
                iconRes = R.drawable.flomo_icon_random_walk,
                onClick = { navigate(RouteName.RANDOM_WALK) }
            )
        }
        item {
            // flomo 的「认知地图」就是笔记之间的关联图，对应本站的笔记图谱页
            DrawerMenuRow(
                label = R.string.drawer_cognitive_map.string,
                iconRes = R.drawable.flomo_icon_cognitive_map,
                onClick = { navigateRoot(RouteName.MEMO_GRAPH) }
            )
        }

        // `drawer_widget`：紧跟在认知地图后面，是抽屉里的第一条分隔型内容
        if (widgetBannerVisible) {
            item {
                WidgetBanner(
                    onClick = { pinWidget() },
                    onDismiss = { widgetBannerVisible = false },
                )
            }
        }

        // 标签：flomo 抽屉里没有，但这站靠它做标签重命名/删除，降权放在菜单下面
        item { DrawerSectionLabel(R.string.drawer_pinned_tags.string) }
        memosViewModel.tags.take(6).toList().forEach { tag ->
            item(key = "tag-$tag") {
                TagDrawerItem(
                    tag = tag,
                    selected = false,
                    memosNavController = memosNavController,
                    drawerState = drawerState,
                    onLongClick = { tagToManage = tag },
                    onMoreClick = { tagToManage = tag }
                )
            }
        }

        item { DrawerSectionLabel(R.string.drawer_more.string) }
        val moreEntries = buildList {
            if (hasExplore) add(R.string.explore.string to RouteName.EXPLORE)
            add(R.string.resources.string to RouteName.RESOURCE)
            add(R.string.archived.string to RouteName.ARCHIVED)
            add(R.string.stats.string to RouteName.STATS)
            add(R.string.archive_browse.string to RouteName.ARCHIVE_BROWSE)
            add(R.string.trash.string to RouteName.TRASH)
            add(R.string.settings.string to RouteName.SETTINGS)
        }
        moreEntries.forEach { (label, route) ->
            item(key = "more-$route") {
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

    if (showWechatHint) {
        AlertDialog(
            onDismissRequest = { showWechatHint = false },
            title = { Text(R.string.drawer_wechat_input.string) },
            text = { Text(R.string.wechat_input_desc.string) },
            confirmButton = {
                TextButton(onClick = { showWechatHint = false }) {
                    Text(R.string.confirm.string)
                }
            }
        )
    }

    LaunchedEffect(Unit) {
        memosViewModel.loadTags()
    }
}

/** `color/font` = #454545、`color/fontHint` = #9D9D9D、`color/font_gray_dark` = #323232 */
private val DrawerName = Color(0xFF454545)
private val DrawerHint = Color(0xFF9D9D9D)
private val DrawerLabel = Color(0xFF323232)
private val DrawerGreen = Color(0xFF30CF79)
private val DrawerRedDot = Color(0xFFE47571)
private val DrawerDivider = Color(0xFFE2E2E2)

/** `user_info`：48dp 高，名字 18sp + PRO 徽章；右侧铃铛 + 设置各 36dp。没有头像。 */
@Composable
private fun DrawerHeader(
    name: String,
    onNameClick: () -> Unit,
    onBellClick: () -> Unit,
    onSettingClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 4.dp, top = 28.dp)
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onNameClick),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = name,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = DrawerName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // 名字过长时先压缩名字，别把徽章和右侧图标挤出屏幕
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(6.dp))
            UpgradeProBadge()
        }
        DrawerIconButton(R.drawable.flomo_ic_bell, R.string.drawer_review_reminder.string, onBellClick)
        Spacer(modifier = Modifier.width(2.dp))
        DrawerIconButton(R.drawable.flomo_ic_setting_setting, R.string.settings.string, onSettingClick)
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
            tint = DrawerName
        )
    }
}

/** `statLayout`：26sp 粗体数字 + 12sp 说明，两行都是 #9D9D9D；左 / 中 / 右三列。 */
@Composable
private fun DrawerStats(memos: Int, tags: Int, days: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 16.dp)
    ) {
        listOf(
            memos.toString() to R.string.drawer_stat_memos.string,
            tags.toString() to R.string.drawer_stat_tags.string,
            days.toString() to R.string.drawer_stat_days.string,
        ).forEachIndexed { index, (value, label) ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = when (index) {
                    0 -> Alignment.Start
                    1 -> Alignment.CenterHorizontally
                    else -> Alignment.End
                }
            ) {
                Text(
                    text = value,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = DrawerHint
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = label, fontSize = 12.sp, color = DrawerHint)
            }
        }
    }
}

/**
 * 贡献图。方块 11dp + 3dp 间距（`contribution_*` 的圆角是 2dp），
 * 颜色用 flomo 自己的五档：`#EFEFEF / #DEF0E4 / #B5E0C6 / #7DCC9E / #4EA87A / #2E8B57`。
 * 今天那格画绿描边空心 —— flomo 用 `contribution_0_today` 也是这个思路。
 */
@Composable
private fun DrawerContribution(
    days: List<DailyUsageStat>,
    modifier: Modifier = Modifier,
) {
    val today = LocalDate.now()
    val firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val counts = remember(days) { days.associate { it.date to it.count } }
    val cell = 11.dp
    val gap = 3.dp

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val weeks = (((maxWidth + gap) / (cell + gap)).toInt()).coerceIn(6, 26)
        val thisWeekStart = today.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
        val gridStart = thisWeekStart.minusWeeks((weeks - 1).toLong())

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
            Spacer(modifier = Modifier.height(6.dp))
            Box(modifier = Modifier.fillMaxWidth().height(14.dp)) {
                for (week in 0 until weeks) {
                    val weekDate = gridStart.plusDays((week * 7).toLong())
                    val previous = gridStart.plusDays(((week - 1) * 7).toLong())
                    if (week == 0 || weekDate.monthValue != previous.monthValue) {
                        Text(
                            text = "${weekDate.monthValue}月",
                            fontSize = 10.sp,
                            color = DrawerHint,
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
private fun HeatCell(size: Dp, count: Int?, isToday: Boolean) {
    val shape = RoundedCornerShape(2.dp)
    val background = when {
        count == null -> Color.Transparent
        count == 0 -> Color(0xFFEFEFEF)
        count <= 2 -> Color(0xFFDEF0E4)
        count <= 5 -> Color(0xFFB5E0C6)
        count <= 10 -> Color(0xFF7DCC9E)
        count <= 20 -> Color(0xFF4EA87A)
        else -> Color(0xFF2E8B57)
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(background)
            .then(if (isToday) Modifier.border(1.dp, DrawerGreen, shape) else Modifier)
    )
}

/**
 * 一个菜单行，等价于 `Drawer_Item_Layout`：左右 14dp、上下 10dp，
 * 16dp 图标 + 10dp 间距 + 16sp 粗体文字。
 */
@Composable
private fun DrawerMenuRow(
    label: String,
    onClick: () -> Unit,
    @DrawableRes iconRes: Int? = null,
    selected: Boolean = false,
    indent: Dp = 0.dp,
    dot: Boolean = false,
    badge: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(10.dp)
    val contentColor = if (selected) Color.White else DrawerLabel

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
            .clip(shape)
            .background(if (selected) DrawerGreen else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = 12.dp + indent, end = 4.dp)
            .heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = contentColor
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (dot) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(DrawerRedDot)
            )
        }
        if (badge != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .height(16.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (selected) Color(0x33FFFFFF) else Color(0xFF949494))
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = badge, fontSize = 8.sp, color = Color.White)
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** `bg_drawer_widget`：4.7% 黑底 + 6dp 圆角、padding 8dp、上边距 20dp。 */
@Composable
private fun WidgetBanner(onClick: () -> Unit, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0x0C000000))
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.flomo_ic_widget_phone),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = DrawerLabel
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = R.string.drawer_add_widget.string,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = DrawerLabel,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.flomo_icon_close_svg),
                contentDescription = R.string.cancel.string,
                modifier = Modifier.size(12.dp),
                tint = DrawerHint
            )
        }
    }
}

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = DrawerHint,
        modifier = Modifier.padding(start = 12.dp, top = 18.dp, bottom = 4.dp)
    )
}

/** 「更多」里的次级入口：矮一行、弱一档，不跟主菜单抢注意力。 */
@Composable
private fun DrawerSecondaryItem(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = DrawerHint,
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

/**
 * 「⚡升级 PRO」。flomo 对非会员显示这枚胶囊（`aiAgentTrialBadgeBackground` = #FAE7CC 底，
 * `color/brown60` = #9C6E35 字）；会员才换成灰色的 `common_pro_normal` 矢量图。
 * 本站没有会员体系，按非会员态还原：纯装饰，点击落到整行的账号页，不留死区。
 */
@Composable
private fun UpgradeProBadge() {
    Row(
        modifier = Modifier
            .height(18.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFFFAE7CC))
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "⚡", fontSize = 10.sp, color = Color(0xFFE8A33D))
        Spacer(modifier = Modifier.width(2.dp))
        Text(
            text = R.string.upgrade_pro.string,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF9C6E35)
        )
    }
}
