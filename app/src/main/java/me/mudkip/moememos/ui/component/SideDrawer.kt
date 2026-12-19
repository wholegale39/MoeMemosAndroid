package me.mudkip.moememos.ui.component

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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.data.model.DailyUsageStat
import me.mudkip.moememos.data.model.Settings
import me.mudkip.moememos.data.model.UserSettings
import me.mudkip.moememos.ext.settingsDataStore
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.page.memos.SearchTypeFilter
import me.mudkip.moememos.ui.page.common.LocalRootNavController
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.viewmodel.LocalMemos
import me.mudkip.moememos.viewmodel.LocalUserState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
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

    var widgetBannerVisible by remember { mutableStateOf(true) }
    var memosExpanded by remember { mutableStateOf(false) }
    var showWechatHint by remember { mutableStateOf(false) }
    var reviewedToday by remember(context) {
        mutableStateOf(FlomoReviewMarks.reviewedToday(context))
    }

    // flomo 的两个标签分组都能点标题折叠（`view_tag_group_header` 整行可点）。
    var pinnedExpanded by rememberSaveable { mutableStateOf(true) }
    var allExpanded by rememberSaveable { mutableStateOf(true) }
    var tagToEdit by remember { mutableStateOf<String?>(null) }
    var tagToMove by remember { mutableStateOf<String?>(null) }
    var tagToDelete by remember { mutableStateOf<String?>(null) }
    var showTagSort by remember { mutableStateOf(false) }
    var showHelpCenter by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    // 置顶 / 手排顺序 / 标签 emoji 都是纯客户端偏好，跟随账号存在本地 DataStore。
    val settings by context.settingsDataStore.data.collectAsState(initial = Settings())
    val currentSettings = settings.usersList
        .firstOrNull { it.accountKey == settings.currentUser }
        ?.settings
        ?: UserSettings()

    fun updateCurrentUserSettings(transform: (UserSettings) -> UserSettings) {
        scope.launch(Dispatchers.IO) {
            context.settingsDataStore.updateData { existing ->
                val index = existing.usersList.indexOfFirst { it.accountKey == existing.currentUser }
                if (index == -1) {
                    return@updateData existing
                }
                val users = existing.usersList.toMutableList()
                users[index] = users[index].copy(settings = transform(users[index].settings))
                existing.copy(usersList = users)
            }
        }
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

    // 标签分组的数据在 LazyColumn 外面算好：LazyListScope 不是 @Composable 作用域，
    // remember/状态读取都不能放进去。
    val allTags = memosViewModel.tags.toList()
    val orderedTags = remember(allTags, currentSettings.tagOrder) {
        val order = currentSettings.tagOrder.withIndex().associate { (i, t) -> t to i }
        allTags.sortedWith(compareBy<String> { order[it] ?: Int.MAX_VALUE }.thenBy { it })
    }
    val pinnedSet = remember(currentSettings.pinnedTags) { currentSettings.pinnedTags.toSet() }

    // 「全部标签」是一棵按 `父/子` 展开的树（flomo 里 flomo ▾ 下面缩进 360极速 / 地址栏）。
    val tagTree = buildDrawerTagTree(orderedTags)
    val pinnedRoots = tagTree.flatMap { collectPinnedDrawerTags(it, pinnedSet) }
    // 展开状态：tag -> 是否展开子标签。没有子标签的不记。
    val expandedTags = remember { mutableStateMapOf<String, Boolean>() }
    val pinnedRows = flattenDrawerTags(pinnedRoots, expandedTags)
    val allRows = flattenDrawerTags(tagTree, expandedTags)

    fun setPinned(tag: String, pinned: Boolean) {
        updateCurrentUserSettings { s ->
            val list = s.pinnedTags.toMutableList()
            if (pinned) {
                if (tag !in list) list.add(tag)
            } else {
                list.remove(tag)
            }
            s.copy(pinnedTags = list)
        }
    }

    // flomo 真机实测：选中行绿底从 x=56px（16dp）到 x=1038px（296.6dp），
    // 即列表左右各留 16dp；行内再缩进到图标 30dp / 文字 55dp。
    LazyColumn(modifier = Modifier.fillMaxHeight().padding(horizontal = 16.dp)) {
        item {
            DrawerHeader(
                // 侧边栏按需求固定显示自家的名字，不再挂 flomo 的「⚡升级 PRO」徽章
                name = "memos",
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
                modifier = Modifier.padding(start = 11.dp, end = 11.dp, top = 15.dp, bottom = 8.dp),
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
                    onClick = { navigateRoot(RouteName.WIDGET_GALLERY) },
                    onDismiss = { widgetBannerVisible = false },
                )
            }
        }

        // 标签：flomo 分成「置顶标签」和「全部标签」两组，两个标题都能点折叠；
        // 「全部标签」右侧还有一枚排序。标题用 color/gold #DCD1BA、12sp 粗体。
        // 标签本身按 `父/子` 成树：带子标签的行才有展开箭头，展开后在下面缩进显示。
        if (orderedTags.isNotEmpty()) {
            item {
                DrawerGroupHeader(
                    label = R.string.tag_group_pinned.string,
                    expanded = pinnedExpanded,
                    onToggle = { pinnedExpanded = !pinnedExpanded },
                    modifier = Modifier.padding(top = 22.dp),
                )
            }
            if (pinnedExpanded) {
                if (pinnedRows.isEmpty()) {
                    item {
                        Text(
                            text = R.string.tag_group_pinned_empty.string,
                            fontSize = 13.sp,
                            color = DrawerHint,
                            modifier = Modifier.padding(start = 30.dp, top = 2.dp, bottom = 6.dp)
                        )
                    }
                } else {
                    pinnedRows.forEach { row ->
                        val tag = row.node.tag
                        item(key = "pinned-tag-$tag") {
                            TagDrawerItem(
                                tag = tag,
                                selected = false,
                                memosNavController = memosNavController,
                                drawerState = drawerState,
                                emoji = currentSettings.tagEmojis[tag],
                                pinned = true,
                                depth = row.depth,
                                hasChildren = row.node.children.isNotEmpty(),
                                expanded = row.expanded,
                                onToggleExpand = {
                                    expandedTags[tag] = !(expandedTags[tag] ?: false)
                                },
                                onTogglePin = { setPinned(tag, false) },
                                onRename = { tagToEdit = tag },
                                onMove = { tagToMove = tag },
                                onDelete = { tagToDelete = tag },
                            )
                        }
                    }
                }
            }

            item {
                DrawerGroupHeader(
                    label = R.string.tag_group_all.string,
                    expanded = allExpanded,
                    onToggle = { allExpanded = !allExpanded },
                    onSortClick = { showTagSort = true },
                )
            }
            if (allExpanded) {
                allRows.forEach { row ->
                    val tag = row.node.tag
                    item(key = "tag-$tag") {
                        TagDrawerItem(
                            tag = tag,
                            selected = false,
                            memosNavController = memosNavController,
                            drawerState = drawerState,
                            emoji = currentSettings.tagEmojis[tag],
                            pinned = false,
                            depth = row.depth,
                            hasChildren = row.node.children.isNotEmpty(),
                            expanded = row.expanded,
                            onToggleExpand = {
                                expandedTags[tag] = !(expandedTags[tag] ?: false)
                            },
                            onTogglePin = { setPinned(tag, true) },
                            onRename = { tagToEdit = tag },
                            onMove = { tagToMove = tag },
                            onDelete = { tagToDelete = tag },
                        )
                    }
                }
            }
        }

        // flomo 的抽屉最底部只有两项：回收站和帮助中心（设置走右上角齿轮）。
        // 本站特有的「发现 / 资源 / 归档 / 我的统计 / 按月归档」挪到设置页的「更多功能」里。
        item { Spacer(modifier = Modifier.height(10.dp)) }
        item {
            DrawerMenuRow(
                label = R.string.trash.string,
                iconRes = R.drawable.flomo_ic_lucide_trash_2,
                indent = 3.dp,
                onClick = { navigateRoot(RouteName.TRASH) }
            )
        }
        item {
            DrawerMenuRow(
                label = R.string.drawer_help_center.string,
                iconRes = R.drawable.flomo_ic_help_circle,
                indent = 3.dp,
                onClick = { showHelpCenter = true }
            )
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    tagToEdit?.let { tag ->
        TagEditDialog(
            tag = tag,
            emoji = currentSettings.tagEmojis[tag],
            onSave = { newName, emoji ->
                scope.launch {
                    if (newName != tag) {
                        memosViewModel.renameTag(tag, newName)
                    }
                    updateCurrentUserSettings { s ->
                        // 改名后置顶/顺序/图标里的旧 key 一起搬过去，否则这些偏好会丢。
                        val emojis = s.tagEmojis.toMutableMap()
                        val inherited = emojis.remove(tag)
                        val finalEmoji = emoji ?: inherited
                        if (!finalEmoji.isNullOrBlank()) emojis[newName] = finalEmoji
                        s.copy(
                            tagEmojis = emojis,
                            pinnedTags = s.pinnedTags.map { if (it == tag) newName else it },
                            tagOrder = s.tagOrder.map { if (it == tag) newName else it },
                        )
                    }
                    tagToEdit = null
                }
            },
            onDismiss = { tagToEdit = null }
        )
    }

    tagToMove?.let { tag ->
        TagMoveDialog(
            tag = tag,
            candidates = allTags.filter { it != tag && !it.startsWith("$tag/") },
            onMove = { parent ->
                scope.launch {
                    memosViewModel.moveTag(tag, parent)
                    tagToMove = null
                }
            },
            onDismiss = { tagToMove = null }
        )
    }

    tagToDelete?.let { tag ->
        AlertDialog(
            onDismissRequest = { tagToDelete = null },
            title = { Text(R.string.tag_delete_title.string) },
            text = { Text(context.getString(R.string.tag_delete_message, tag)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        memosViewModel.removeTag(tag)
                        updateCurrentUserSettings { s ->
                            s.copy(
                                pinnedTags = s.pinnedTags - tag,
                                tagOrder = s.tagOrder - tag,
                                tagEmojis = s.tagEmojis - tag,
                            )
                        }
                        tagToDelete = null
                    }
                }) {
                    Text(R.string.delete.string, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { tagToDelete = null }) { Text(R.string.cancel.string) }
            }
        )
    }

    if (showTagSort) {
        TagSortDialog(
            tags = orderedTags,
            onSave = { order ->
                updateCurrentUserSettings { it.copy(tagOrder = order) }
                showTagSort = false
            },
            onDismiss = { showTagSort = false }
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

    if (showHelpCenter) {
        AlertDialog(
            onDismissRequest = { showHelpCenter = false },
            title = { Text(R.string.drawer_help_center.string) },
            text = { Text(R.string.help_center_desc.string) },
            confirmButton = {
                TextButton(onClick = {
                    showHelpCenter = false
                    uriHandler.openUri("https://github.com/wholegale39/MoeMemosAndroid")
                }) {
                    Text(R.string.help_center_open_docs.string)
                }
            },
            dismissButton = {
                TextButton(onClick = { showHelpCenter = false }) {
                    Text(R.string.close.string)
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
            // 真机 user_info 顶到状态栏下 y=144px，无额外上边距；名字墨迹 x=105px（30dp）
            .padding(start = 14.dp, end = 10.dp)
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
            tint = DrawerHint
        )
    }
}

/** `statLayout`：26sp 粗体数字 + 12sp 说明，两行都是 #9D9D9D；左 / 中 / 右三列。 */
@Composable
private fun DrawerStats(memos: Int, tags: Int, days: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 16.dp)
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
    // flomo 真机 104 实测：月标落在「包含某月 1 号的那一周」那一列（10 月在列 0、11 月在列 4、
    // 12 月在列 9），说明它的周网格是周一起始，不随系统 Locale 变。
    val firstDayOfWeek = DayOfWeek.MONDAY
    val counts = remember(days) { days.associate { it.date to it.count } }
    // flomo 5.7.0 抽屉真机实测（ContributionGraphView）：
    // 固定 12 列 × 7 行，格子约 51px（14.6dp）、列距约 75.5px（21.6dp → gap 7dp），
    // 首格左边距 ≈3.5dp；月标 12sp，网格下 8dp 起。
    val weeks = 12
    val cell = 14.6.dp
    val gap = 7.dp
    val halfGap = 3.5.dp
    val thisWeekStart = today.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
    val gridStart = thisWeekStart.minusWeeks((weeks - 1).toLong())

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = halfGap),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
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
        Box(modifier = Modifier.fillMaxWidth().heightIn(min = 20.dp)) {
            for (week in 0 until weeks) {
                val weekStart = gridStart.plusDays((week * 7).toLong())
                // 这一周里只要跨过某月 1 号，就在这一列标该月（与 flomo 真机 104 的 10/11/12 月位置一致）
                val firstOfMonth = (0 until 7)
                    .map { weekStart.plusDays(it.toLong()) }
                    .firstOrNull { it.dayOfMonth == 1 }
                if (firstOfMonth != null) {
                    Text(
                        text = "${firstOfMonth.monthValue}月",
                        fontSize = 12.sp,
                        lineHeight = 20.sp,
                        color = DrawerHint,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.offset(x = halfGap + (cell + gap) * week),
                    )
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
            .clip(shape)
            .background(if (selected) DrawerGreen else Color.Transparent)
            .clickable(onClick = onClick)
            // flomo 5.7.0 真机实测：图标 x=105px(30dp)、主菜单文字 x=193px(55dp)、
            // 选中绿底 56..1038px（左右各 16dp）。即 16dp 列表边距 + 13dp 行内边距
            // + 16dp 图标 + 10dp 间距 = 55dp。
            .padding(start = 13.dp + indent, end = 13.dp)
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
            // 真机 drawer_widget x=77px（22dp）：列表 16dp 边距 + 6dp
            .padding(start = 6.dp, end = 6.dp, top = 20.dp)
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
private fun DrawerGroupHeader(
    label: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onSortClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onToggle)
            // 真机「置顶标签 / 全部标签」文字墨迹 x=105px（30dp）= 16dp 列表边距 + 14dp
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = DrawerGroupGold,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        if (onSortClick != null) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onSortClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_main_op_sort),
                    contentDescription = R.string.tag_menu_sort.string,
                    modifier = Modifier.size(16.dp),
                    tint = DrawerHint
                )
            }
        }
        Box(
            modifier = Modifier.size(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                    painter = painterResource(R.drawable.flomo_ic_arrow_right),
                    contentDescription = null,
                    modifier = Modifier
                        .size(12.dp)
                        .graphicsLayer { rotationZ = if (expanded) 90f else 0f },
                    tint = DrawerGroupGold
            )
        }
    }
}

/** `color/gold` = #DCD1BA，抽屉里的分组标题用它（不是灰色）。 */
private val DrawerGroupGold = Color(0xFFDCD1BA)

/**
 * 「编辑名称和图标」。flomo 可以给标签挑一个 emoji 当图标；memos 的标签只是正文里的
 * `#文本`，所以图标只能存本地偏好，改名才是真的重写笔记内容。
 */
@Composable
private fun TagEditDialog(
    tag: String,
    emoji: String?,
    onSave: (name: String, emoji: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(tag) { mutableStateOf(tag) }
    var icon by remember(tag, emoji) { mutableStateOf(emoji.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(R.string.tag_edit_title.string) },
        text = {
            Column {
                OutlinedTextField(
                    value = icon,
                    onValueChange = { icon = it.trim().take(4) },
                    singleLine = true,
                    label = { Text(R.string.tag_edit_icon.string) },
                    supportingText = { Text(R.string.tag_edit_icon_hint.string) }
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.replace("#", "").trim() },
                    singleLine = true,
                    label = { Text(R.string.tag_edit_name.string) },
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.trim(), icon.trim().ifBlank { null }) },
                enabled = name.isNotBlank(),
            ) { Text(R.string.confirm.string) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(R.string.cancel.string) }
        }
    )
}

/** 「移动到…」：把标签挂到另一个标签下面，或移回顶层。 */
@Composable
private fun TagMoveDialog(
    tag: String,
    candidates: List<String>,
    onMove: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, candidates) {
        if (query.isBlank()) candidates else candidates.filter { it.contains(query, true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(R.string.tag_move_title.string) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.replace("#", "") },
                    singleLine = true,
                    label = { Text(R.string.search.string, ) },
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    item(key = "root") {
                        MoveTargetRow(
                            label = R.string.tag_move_root.string,
                            onClick = { onMove(null) }
                        )
                    }
                    items(filtered.size) { index ->
                        val target = filtered[index]
                        MoveTargetRow(
                            label = target,
                            onClick = { onMove(target) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(R.string.cancel.string) }
        }
    )
}

@Composable
private fun MoveTargetRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            color = Color(0xFF323232),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 标签排序：flomo 是拖拽列表，这里用上下箭头达成同样的结果。 */
@Composable
private fun TagSortDialog(
    tags: List<String>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val order = remember(tags) { tags.toMutableStateList() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(R.string.tag_sort_title.string) },
        text = {
            Column {
                Text(
                    text = R.string.tag_sort_hint.string,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(order.size) { index ->
                        val tag = order[index]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tag,
                                fontSize = 15.sp,
                                color = Color(0xFF323232),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            SortArrow(enabled = index > 0) {
                                order.removeAt(index)
                                order.add(index - 1, tag)
                            }
                            SortArrow(enabled = index < order.lastIndex, up = false) {
                                order.removeAt(index)
                                order.add(index + 1, tag)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(order.toList()) }) {
                Text(R.string.confirm.string)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(R.string.cancel.string) }
        }
    )
}

@Composable
private fun SortArrow(enabled: Boolean, up: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.flomo_ic_arrow_right),
            contentDescription = null,
            modifier = Modifier
                .size(12.dp)
                .graphicsLayer { rotationZ = if (up) -90f else 90f },
            tint = if (enabled) Color(0xFF323232) else Color(0xFFE0E0E0)
        )
    }
}

/** 标签树节点：memos 的多级标签就是正文里的 `#父/子`。 */
private data class DrawerTagNode(val tag: String, val children: List<DrawerTagNode>)

private data class VisibleTagRow(
    val node: DrawerTagNode,
    val depth: Int,
    val expanded: Boolean,
)

private fun buildDrawerTagTree(ordered: List<String>): List<DrawerTagNode> {
    // memos 服务端返回的标签只有叶子（如「中国/世界格局」），父级「中国」本身没被单独用过时
    // 不在列表里。这里按 order 顺序把所有祖先合成出来，抽屉才会出现可展开的父标签和箭头。
    val nodeOrder = LinkedHashMap<String, Unit>()
    ordered.forEach { tag ->
        if (tag.startsWith("/")) {
            nodeOrder[tag] = Unit
        } else {
            var idx = -1
            while (true) {
                val slash = tag.indexOf('/', idx + 1)
                val prefix = if (slash < 0) tag else tag.substring(0, slash)
                if (prefix.isNotEmpty()) nodeOrder[prefix] = Unit
                if (slash < 0) break
                idx = slash
            }
        }
    }
    val byParent = LinkedHashMap<String, MutableList<String>>()
    nodeOrder.keys.forEach { node ->
        val slash = node.lastIndexOf('/')
        val parent = if (slash <= 0) "" else node.substring(0, slash)
        byParent.getOrPut(parent) { mutableListOf() }.add(node)
    }
    fun build(parent: String): List<DrawerTagNode> = byParent[parent].orEmpty().map { tag ->
        DrawerTagNode(tag, build(tag))
    }
    return build("")
}

/** 置顶的标签作为「置顶标签」组的根；父级没置顶的嵌套标签也单独提上来当根。 */
private fun collectPinnedDrawerTags(
    node: DrawerTagNode,
    pinned: Set<String>,
    out: MutableList<DrawerTagNode> = mutableListOf(),
): List<DrawerTagNode> {
    if (node.tag in pinned) {
        out.add(node)
    } else {
        node.children.forEach { collectPinnedDrawerTags(it, pinned, out) }
    }
    return out
}

private fun flattenDrawerTags(
    nodes: List<DrawerTagNode>,
    expanded: Map<String, Boolean>,
    depth: Int = 0,
    out: MutableList<VisibleTagRow> = mutableListOf(),
): List<VisibleTagRow> {
    nodes.forEach { node ->
        val hasChildren = node.children.isNotEmpty()
        val isExpanded = hasChildren && expanded[node.tag] == true
        out.add(VisibleTagRow(node, depth, isExpanded))
        if (isExpanded) flattenDrawerTags(node.children, expanded, depth + 1, out)
    }
    return out
}
