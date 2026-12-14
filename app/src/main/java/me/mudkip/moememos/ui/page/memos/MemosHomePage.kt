package me.mudkip.moememos.ui.page.memos

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerState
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
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.component.FlomoComposerBar
import me.mudkip.moememos.ui.component.FlomoHomeTopBar
import me.mudkip.moememos.ui.component.FlomoFeatureBar
import me.mudkip.moememos.ui.component.FlomoFeatureEntry
import me.mudkip.moememos.ui.component.SyncStatusBadge
import me.mudkip.moememos.ui.page.common.LocalRootNavController
import me.mudkip.moememos.ui.component.FlomoReviewMarks
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.viewmodel.LocalMemos
import me.mudkip.moememos.viewmodel.LocalUserState
import me.mudkip.moememos.viewmodel.ManualSyncResult
import java.net.URLEncoder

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
    val syncStatus by memosViewModel.syncStatus.collectAsState()

    var syncAlert by remember { mutableStateOf<HomeSyncAlert?>(null) }
    val context = LocalContext.current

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
                    actions = {
                        if (currentAccount !is Account.Local) {
                            SyncStatusBadge(
                                syncing = syncStatus.syncing,
                                unsyncedCount = syncStatus.unsyncedCount,
                                onSync = {
                                    scope.launch {
                                        requestManualSync()
                                    }
                                }
                            )
                        }
                    }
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

        // flomo 的核心输入入口是这条常驻的浮动输入条，而不是右下角的 FAB。
        // 点整条或左侧「+」进全屏编辑页；点右侧麦克风直接起语音识别。
        bottomBar = {
            FlomoComposerBar(
                hint = R.string.any_thoughts_placeholder.string,
                onClick = { rootNavController.navigate(RouteName.INPUT) },
                onMicClick = { rootNavController.navigate(RouteName.INPUT_VOICE) }
            )
        },

        content = { innerPadding ->
            MemosList(
                lazyListState = listState,
                contentPadding = innerPadding,
                additionalBottomPadding = MemoListComposerAvoidancePadding,
                typeFilter = SearchTypeFilter.ALL,
                onRefresh = { requestManualSync() },
                onTagClick = { tag ->
                    navController.navigate("${RouteName.TAG}/${URLEncoder.encode(tag, "UTF-8")}") {
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    )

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
