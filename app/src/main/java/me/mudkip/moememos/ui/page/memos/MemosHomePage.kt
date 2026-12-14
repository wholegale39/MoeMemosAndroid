package me.mudkip.moememos.ui.page.memos

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.component.FlomoComposerBar
import me.mudkip.moememos.ui.component.FlomoComposerSheet
import me.mudkip.moememos.ui.component.FlomoHomeTopBar
import me.mudkip.moememos.ui.component.FlomoFeatureBar
import me.mudkip.moememos.ui.component.FlomoFeatureEntry
import me.mudkip.moememos.ui.component.SyncStatusBadge
import me.mudkip.moememos.ui.page.common.LocalRootNavController
import me.mudkip.moememos.ui.component.FlomoReviewMarks
import me.mudkip.moememos.ui.component.HomeEmptyState
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.util.extractCustomTags
import me.mudkip.moememos.viewmodel.LocalMemos
import me.mudkip.moememos.viewmodel.LocalUserState
import me.mudkip.moememos.viewmodel.ManualSyncResult
import java.net.URLEncoder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemosHomePage(
    drawerState: DrawerState? = null,
    navController: NavHostController
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val rootNavController = LocalRootNavController.current
    val memosViewModel = LocalMemos.current
    val userStateViewModel = LocalUserState.current
    val currentAccount by userStateViewModel.currentAccount.collectAsState()
    val currentUser = userStateViewModel.currentUser
    val syncStatus by memosViewModel.syncStatus.collectAsState()

    var syncAlert by remember { mutableStateOf<HomeSyncAlert?>(null) }
    val context = LocalContext.current

    // 发笔记弹层。flomo 的入口是「底部弹层」而不是整屏编辑页：
    // 弹层只处理一句纯文本，图片/视频/可见性这些还是走整屏编辑页（工具条最右的「…」）。
    var showComposer by remember { mutableStateOf(false) }
    var composerText by remember { mutableStateOf(TextFieldValue()) }
    var composerSending by remember { mutableStateOf(false) }

    // flomo 顶部那排白胶囊是**功能入口**，不是筛选 tab。实测 id：
    // appBarInsightLayout / appBarReviewLayout / appBarRandomWalkLayout，
    // 图标是 ic_scroll_insight / ic_scroll_review / icon_random_walk。
    // 会员那个入口（freeMembershipRedDot）这个 app 没有对应能力，去掉了。
    var reviewedToday by remember { mutableStateOf(FlomoReviewMarks.reviewedToday(context)) }
    val entries = listOf(
        FlomoFeatureEntry(R.string.insight_title.string, R.drawable.flomo_ic_scroll_insight),
        FlomoFeatureEntry(
            R.string.daily_review.string,
            R.drawable.flomo_ic_scroll_review,
            showDot = !reviewedToday
        ),
        FlomoFeatureEntry(R.string.random_walk.string, R.drawable.flomo_icon_random_walk),
    )

    suspend fun requestManualSync() {
        when (val result = memosViewModel.refreshMemos()) {
            ManualSyncResult.Completed -> Unit
            is ManualSyncResult.Blocked -> {
                syncAlert = HomeSyncAlert.Blocked(result.message)
            }
            is ManualSyncResult.Failed -> {
                syncAlert = HomeSyncAlert.Failed(result.message)
            }
        }
    }

    suspend fun rebuild() {
        when (val result = memosViewModel.rebuildFromRemote()) {
            ManualSyncResult.Completed -> Unit
            is ManualSyncResult.Blocked -> {
                syncAlert = HomeSyncAlert.Blocked(result.message)
            }
            is ManualSyncResult.Failed -> {
                syncAlert = HomeSyncAlert.Failed(result.message)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            // flomo 是两层：48dp 操作栏（汉堡 + 同步 + 搜索）压在上面，
            // 64dp 胶囊栏在下面，两者都跟页面同色、无 elevation。
            // 之前把它们挤进一条 64dp 的栏里，胶囊和图标互相抢宽度，跟 flomo 不是一回事。
            Column {
                FlomoHomeTopBar(
                    onMenuClick = drawerState?.let {
                        { scope.launch { it.open() } }
                    },
                    onSearchClick = { navController.navigate(RouteName.SEARCH) },
                    title = currentUser?.name?.takeIf { it.isNotBlank() }
                        ?: R.string.moe_memos.string,
                    onTitleClick = { rootNavController.navigate(RouteName.ACCOUNT) },
                    // flomo 顶栏右侧只有一枚搜索。这里也不放同步按钮：
                    // 同步仍然可用（下拉刷新 + 详情页），但不在标题行抢位置。
                )
                FlomoFeatureBar(
                    entries = entries,
                    onEntryClick = { index ->
                        when (index) {
                            0 -> navController.navigate(RouteName.AI_INSIGHT)
                            1 -> {
                                FlomoReviewMarks.markReviewedToday(context)
                                reviewedToday = true
                                navController.navigate(RouteName.DAILY_REVIEW)
                            }
                            else -> navController.navigate(RouteName.RANDOM_WALK)
                        }
                    }
                )
            }
        },

        // 点整条或左侧「+」弹出发笔记弹层；右侧麦克风直接起语音识别；
        // 最右边那颗圆点是同一弹层的拇指位入口。
        bottomBar = {
            FlomoComposerBar(
                hint = R.string.composer_hint_home.string,
                onClick = { showComposer = true },
                onQuickClick = { showComposer = true },
                onMicClick = { rootNavController.navigate(RouteName.INPUT_VOICE) }
            )
        },

        content = { innerPadding ->
            MemosList(
                lazyListState = listState,
                contentPadding = innerPadding,
                additionalBottomPadding = MemoListComposerAvoidancePadding,
                typeFilter = SearchTypeFilter.ALL,
                // flomo 卡片自带时间戳，列表里没有「今天 / 昨天」分隔条
                showDayHeaders = false,
                onRefresh = { requestManualSync() },
                onTagClick = { tag ->
                    navController.navigate("${RouteName.TAG}/${URLEncoder.encode(tag, "UTF-8")}") {
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                emptyContent = {
                    // 空态要说清楚「本地空」是哪一种：真的没写过，还是这次没同步下来。
                    HomeEmptyState(
                        syncing = syncStatus.syncing,
                        // 同步器自己的错误优先；自动同步被版本策略拦下的原因
                        // 记在 ViewModel 上，两个都要给用户看到。
                        syncError = syncStatus.errorMessage ?: memosViewModel.errorMessage,
                        canRebuild = currentAccount !is Account.Local,
                        onRetry = { scope.launch { requestManualSync() } },
                        onRebuild = { scope.launch { rebuild() } },
                        modifier = Modifier.fillParentMaxSize(),
                    )
                }
            )
        }
    )

    if (showComposer) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showComposer = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = null,
        ) {
            FlomoComposerSheet(
                value = composerText,
                onValueChange = { composerText = it },
                canSend = composerText.text.isNotBlank() && !composerSending,
                onSend = {
                    val content = composerText.text.trim()
                    if (content.isNotEmpty() && !composerSending) {
                        composerSending = true
                        scope.launch {
                            val tags = extractCustomTags(content).toList()
                            memosViewModel.createMemo(content, tags)
                            composerSending = false
                            composerText = TextFieldValue()
                            showComposer = false
                        }
                    }
                },
                onMore = {
                    // 把草稿交给整屏编辑页，继续加图片 / 附件 / 可见性
                    showComposer = false
                    rootNavController.navigate(RouteName.INPUT)
                },
                onMic = {
                    showComposer = false
                    rootNavController.navigate(RouteName.INPUT_VOICE)
                },
            )
        }
    }

    when (val alert = syncAlert) {
        null -> Unit
        is HomeSyncAlert.Blocked -> {
            AlertDialog(
                onDismissRequest = { syncAlert = null },
                title = { Text(R.string.unsupported_memos_version_title.string) },
                text = { Text(alert.message) },
                confirmButton = {
                    TextButton(onClick = { syncAlert = null }) {
                        Text(R.string.close.string)
                    }
                }
            )
        }
        is HomeSyncAlert.Failed -> {
            AlertDialog(
                onDismissRequest = { syncAlert = null },
                title = { Text(R.string.sync_failed.string) },
                text = { Text(alert.message) },
                confirmButton = {
                    TextButton(onClick = { syncAlert = null }) {
                        Text(R.string.close.string)
                    }
                }
            )
        }
    }
}

/**
 * 输入条本身已经由 Scaffold 的 bottomBar 让出了高度，这里只补一点呼吸感，
 * 免得最后一条笔记紧贴着浮起的卡片。
 */
private val MemoListComposerAvoidancePadding = 8.dp

private sealed class HomeSyncAlert {
    data class Blocked(val message: String) : HomeSyncAlert()
    data class Failed(val message: String) : HomeSyncAlert()
}
