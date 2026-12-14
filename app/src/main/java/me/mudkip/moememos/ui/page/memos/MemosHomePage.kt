package me.mudkip.moememos.ui.page.memos

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LabelOff
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.component.FlomoComposerBar
import me.mudkip.moememos.ui.component.FlomoTabBar
import me.mudkip.moememos.ui.component.FlomoTabItem
import me.mudkip.moememos.ui.component.SyncStatusBadge
import me.mudkip.moememos.ui.page.common.LocalRootNavController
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
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    // flomo 顶部那排胶囊不只是导航，切换的是「视图」。这里映射到
    // SearchTypeFilter 的五种内容类型，切换时列表就地过滤，不换页面。
    val filters = SearchTypeFilter.entries
    val tabs = listOf(
        FlomoTabItem(R.string.search_type_all.string, Icons.Outlined.Notes),
        FlomoTabItem(R.string.search_type_image.string, Icons.Outlined.Image),
        FlomoTabItem(R.string.search_type_link.string, Icons.Outlined.Link),
        FlomoTabItem(R.string.search_type_attachment.string, Icons.Outlined.AttachFile),
        FlomoTabItem(R.string.search_type_untagged.string, Icons.Outlined.LabelOff),
    )
    val typeFilter = filters[selectedTab.coerceIn(0, filters.lastIndex)]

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
            FlomoTabBar(
                tabs = tabs,
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                navigationIcon = if (drawerState != null) {
                    {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Filled.Menu,
                                contentDescription = R.string.menu.string,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                } else {
                    null
                },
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
                    IconButton(
                        onClick = { navController.navigate(RouteName.SEARCH) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = R.string.search.string,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            )
        },

        // flomo 的核心输入入口是这条常驻的浮动输入条，而不是右下角的 FAB。
        // 点整条或右侧圆形按钮都直接进全屏编辑页。
        bottomBar = {
            FlomoComposerBar(
                hint = R.string.any_thoughts_placeholder.string,
                onClick = { rootNavController.navigate(RouteName.INPUT) }
            )
        },

        content = { innerPadding ->
            MemosList(
                lazyListState = listState,
                contentPadding = innerPadding,
                additionalBottomPadding = MemoListComposerAvoidancePadding,
                typeFilter = typeFilter,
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
