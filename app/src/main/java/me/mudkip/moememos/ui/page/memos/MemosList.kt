package me.mudkip.moememos.ui.page.memos

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.local.entity.MemoEntity
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.data.model.MemoEditGesture
import me.mudkip.moememos.data.model.Settings
import me.mudkip.moememos.ext.settingsDataStore
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.component.EmptyMemosHint
import me.mudkip.moememos.ui.component.MemosCard
import me.mudkip.moememos.ui.page.common.LocalRootNavController
import me.mudkip.moememos.ui.util.edgeToEdgeContentPadding
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.viewmodel.LocalMemos
import me.mudkip.moememos.viewmodel.LocalUserState
import me.mudkip.moememos.viewmodel.ManualSyncResult
import timber.log.Timber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemosList(
    contentPadding: PaddingValues,
    lazyListState: LazyListState = rememberLazyListState(),
    tag: String? = null,
    searchString: String? = null,
    timeRangeStart: java.time.Instant? = null,
    typeFilter: SearchTypeFilter = SearchTypeFilter.ALL,
    additionalBottomPadding: Dp = 16.dp,
    onRefresh: (suspend () -> Unit)? = null,
    onTagClick: ((String) -> Unit)? = null,
    // flomo 首页卡片自己带时间戳，卡片之间没有「今天 / 昨天」分隔条；
    // 这里是给「那年今日」这类没法用时间区间表达的过滤留的口子。
    showDayHeaders: Boolean = true,
    predicate: ((MemoEntity) -> Boolean)? = null,
    // 首页下拉菜单：排序方式（0 新到旧 / 1 旧到新）与笔记来源筛选（all 或来源代码）
    sortOrder: Int = 0,
    sourceFilter: String = "all",
    // 空态默认是「记录此刻的想法…」。首页要显示的是**同步状态**（本地空=没拉下来
    // 还是真的没写过），所以允许外部替换整块空态。
    emptyContent: (@Composable androidx.compose.foundation.lazy.LazyItemScope.() -> Unit)? = null,
) {
    val context = LocalContext.current
    val navController = LocalRootNavController.current
    val viewModel = LocalMemos.current
    val userStateViewModel = LocalUserState.current
    val currentAccount by userStateViewModel.currentAccount.collectAsState()
    val settings by context.settingsDataStore.data.collectAsState(initial = Settings())
    val editGesture = settings.usersList
        .firstOrNull { it.accountKey == settings.currentUser }
        ?.settings
        ?.editGesture
    val refreshState = rememberPullToRefreshState()
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    var syncAlert by remember { mutableStateOf<PullRefreshSyncAlert?>(null) }
    val memoSources = settings.memoSources
    val filteredMemos = remember(
        viewModel.memos.toList(), tag, searchString, timeRangeStart, typeFilter, predicate,
        sortOrder, sourceFilter, memoSources
    ) {
        val pinned = viewModel.memos.filter { it.pinned }.sortedByDescending { it.date }
        val nonPinned = viewModel.memos.filter { !it.pinned }.let {
            if (sortOrder == 1) it.sortedBy { m -> m.date } else it.sortedByDescending { m -> m.date }
        }
        var fullList = pinned + nonPinned

        tag?.let { tag ->
            fullList = fullList.filter { memo ->
                memo.content.contains("#$tag") ||
                        memo.content.contains("#$tag/")
            }
        }

        timeRangeStart?.let { start ->
            fullList = fullList.filter { memo ->
                memo.date.isAfter(start)
            }
        }

        searchString?.let { searchString ->
            if (searchString.isNotEmpty()) {
                fullList = fullList.filter { memo ->
                    memo.content.contains(searchString, true)
                }
            }
        }

        if (typeFilter != SearchTypeFilter.ALL) {
            fullList = fullList.filter { typeFilter.matches(it) }
        }

        predicate?.let { filter ->
            fullList = fullList.filter { filter(it) }
        }

        if (sourceFilter != "all") {
            fullList = fullList.filter { memo ->
                (memoSources[memo.identifier] ?: "remote") == sourceFilter
            }
        }

        fullList
    }
    val anyFilterActive = tag != null || !searchString.isNullOrEmpty() ||
        timeRangeStart != null || typeFilter != SearchTypeFilter.ALL || predicate != null
    var listTopId: String? by rememberSaveable {
        mutableStateOf(null)
    }
    val listContentPadding = edgeToEdgeContentPadding(
        contentPadding,
        additionalBottomPadding
    )
    val openMemo: (MemoEntity) -> Unit = remember(navController) {
        { selectedMemo ->
            navController.navigate(
                "${RouteName.MEMO_DETAIL}?memoId=${Uri.encode(selectedMemo.identifier)}"
            )
        }
    }
    val showSyncBadge = currentAccount !is Account.Local
    val fallbackEditGesture = editGesture ?: MemoEditGesture.NONE

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            isRefreshing = true
            scope.launch {
                if (onRefresh != null) {
                    onRefresh()
                } else {
                    when (val result = viewModel.refreshMemos()) {
                        ManualSyncResult.Completed -> Unit
                        is ManualSyncResult.Blocked -> {
                            syncAlert = PullRefreshSyncAlert.Blocked(result.message)
                        }
                        is ManualSyncResult.Failed -> {
                            syncAlert = PullRefreshSyncAlert.Failed(result.message)
                        }
                    }
                }
                isRefreshing = false
            }
        },
        state = refreshState,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(contentPadding),
            state = lazyListState,
            contentPadding = listContentPadding,
            // flomo 真机卡片间隙 36px（≈10dp）；首条卡片顶在列表顶部（下面紧贴 appBar 结束 y=536）。
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filteredMemos.isEmpty() && anyFilterActive) {
                item(key = "no_result") {
                    Text(
                        text = R.string.search_no_result.string,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 24.dp)
                    )
                }
            }
            if (filteredMemos.isEmpty() && !anyFilterActive) {
                item(key = "empty_state") {
                    if (emptyContent != null) {
                        emptyContent()
                    } else {
                        EmptyMemosHint(modifier = Modifier.fillParentMaxSize())
                    }
                }
            }
            if (!showDayHeaders) {
                // 首页快路径：直接 items(key/contentType)，卡片参数全部稳定，滚动时不重建 item lambda
                items(
                    items = filteredMemos,
                    key = { it.identifier },
                    contentType = { "memo" }
                ) { memo ->
                    MemosCard(
                        memo = memo,
                        onClick = openMemo,
                        editGesture = fallbackEditGesture,
                        previewMode = true,
                        showSyncStatus = showSyncBadge,
                        onTagClick = onTagClick,
                        showMemoSource = settings.showMemoSource,
                        memoSource = memoSources[memo.identifier]
                    )
                }
            } else {
                var lastDayHeader: String? = null
                filteredMemos.forEach { memo ->
                    val dayHeader = dayGroupHeader(memo.date)
                    if (dayHeader != lastDayHeader) {
                        lastDayHeader = dayHeader
                        item(key = "day_$dayHeader") {
                            Text(
                                text = dayHeader,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.outline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 8.dp)
                            )
                        }
                    }
                    item(key = memo.identifier) {
                        MemosCard(
                            memo = memo,
                            onClick = openMemo,
                            editGesture = fallbackEditGesture,
                            previewMode = true,
                            showSyncStatus = showSyncBadge,
                            onTagClick = onTagClick,
                            showMemoSource = settings.showMemoSource,
                            memoSource = memoSources[memo.identifier]
                        )
                    }
                }
            }
        }
    }

    LaunchedEffect(viewModel.errorMessage) {
        viewModel.errorMessage?.let {
            Timber.d(it)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadMemos()
    }

    LaunchedEffect(filteredMemos.firstOrNull()?.identifier) {
        if (listTopId != null && filteredMemos.isNotEmpty() && listTopId != filteredMemos.first().identifier) {
            lazyListState.scrollToItem(0)
        }

        listTopId = filteredMemos.firstOrNull()?.identifier
    }

    when (val alert = syncAlert) {
        null -> Unit
        is PullRefreshSyncAlert.Blocked -> {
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
        is PullRefreshSyncAlert.Failed -> {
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

private sealed class PullRefreshSyncAlert {
    data class Blocked(val message: String) : PullRefreshSyncAlert()
    data class Failed(val message: String) : PullRefreshSyncAlert()
}

private val dayHeaderFormatter = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd")

/**
 * Returns a flomo-style day group header (今天 / 昨天 / 日期) for [instant].
 */
private fun dayGroupHeader(instant: java.time.Instant): String {
    val zone = java.time.ZoneId.systemDefault()
    val date = instant.atZone(zone).toLocalDate()
    val today = java.time.LocalDate.now()
    val yesterday = today.minusDays(1)
    return when (date) {
        today -> me.mudkip.moememos.R.string.today.string
        yesterday -> me.mudkip.moememos.R.string.yesterday.string
        else -> date.format(dayHeaderFormatter)
    }
}
