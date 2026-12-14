package me.mudkip.moememos.ui.page.memos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.service.AiSettingsStorage
import me.mudkip.moememos.data.service.MemoAiService
import me.mudkip.moememos.ext.popBackStackIfLifecycleIsResumed
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.viewmodel.LocalMemos
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private enum class TimeRangeFilter(val labelRes: Int) {
    ALL(R.string.search_time_all),
    LAST_7_DAYS(R.string.search_time_7d),
    LAST_30_DAYS(R.string.search_time_30d),
    THIS_YEAR(R.string.search_time_year);

    fun startInstant(): Instant? {
        val now = Instant.now()
        return when (this) {
            ALL -> null
            LAST_7_DAYS -> now.minus(7, ChronoUnit.DAYS)
            LAST_30_DAYS -> now.minus(30, ChronoUnit.DAYS)
            THIS_YEAR -> now.minus(365, ChronoUnit.DAYS)
        }
    }
}

/**
 * flomo 的快捷搜索。六个入口是**互相独立的预设过滤**，不是时间维度：
 * 前五个是内容类型，最后一个是「那年今日」——同月同日的历史笔记。
 */
private enum class QuickSearch(
    val labelRes: Int,
    val iconRes: Int,
    val type: SearchTypeFilter = SearchTypeFilter.ALL,
) {
    UNTAGGED(R.string.quick_search_untagged, R.drawable.flomo_icon_drawer_tag_slash, SearchTypeFilter.UNTAGGED),
    LINK(R.string.quick_search_link, R.drawable.flomo_icon_search_link, SearchTypeFilter.LINK),
    IMAGE(R.string.quick_search_image, R.drawable.flomo_icon_search_image, SearchTypeFilter.IMAGE),
    VIDEO(R.string.quick_search_video, R.drawable.flomo_icon_search_video, SearchTypeFilter.VIDEO),
    AUDIO(R.string.quick_search_audio, R.drawable.flomo_icon_search_audio, SearchTypeFilter.AUDIO),
    THIS_DAY(R.string.quick_search_this_day, R.drawable.flomo_ic_clock_16),
}

/**
 * 搜索页。
 *
 * 对照 flomo 的实测结构（自上而下）：
 * 1. 一行：实心灰胶囊输入框（放大镜 + 筛选图标）+ 右侧「取消」文字，**没有返回箭头**；
 * 2. 「快捷搜索」小标题 + 2 行 × 3 列白色快捷块（图标 18dp + 14sp 文字，12dp 圆角）；
 * 3. 结果列表；
 * 4. 贴键盘浮起的白色胶囊「用 Agent 找笔记」。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchPage(
    navController: NavHostController,
    // 侧边栏「全部笔记」展开后的五个子筛选直接把类型带进来
    initialType: String? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var timeRange by rememberSaveable { mutableIntStateOf(0) }
    var typeFilter by rememberSaveable {
        mutableStateOf(
            initialType?.let { raw -> SearchTypeFilter.entries.firstOrNull { it.name == raw } }
                ?: SearchTypeFilter.ALL
        )
    }
    var thisDayOnly by rememberSaveable { mutableStateOf(false) }
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showAgentSheet by rememberSaveable { mutableStateOf(false) }

    val memosViewModel = LocalMemos.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val aiStorage = remember { AiSettingsStorage(context) }
    val aiService = remember { MemoAiService() }
    val snackbarHostState = remember { SnackbarHostState() }
    var aiLoading by remember { mutableStateOf(false) }

    fun cancel() = navController.popBackStackIfLifecycleIsResumed(lifecycleOwner)

    fun selectQuick(item: QuickSearch) {
        if (thisDayOnly && item == QuickSearch.THIS_DAY) {
            thisDayOnly = false
            typeFilter = SearchTypeFilter.ALL
            return
        }
        thisDayOnly = item == QuickSearch.THIS_DAY
        typeFilter = item.type
        keyboardController?.hide()
    }

    fun runAgentSearch(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank() || aiLoading) return
        aiLoading = true
        showAgentSheet = false
        scope.launch {
            val settings = aiStorage.get()
            if (!settings.isEnabled) {
                aiLoading = false
                snackbarHostState.showSnackbar(R.string.ai_not_configured.string)
                return@launch
            }
            runCatching { aiService.planSearch(settings, trimmed, memosViewModel.tags) }
                .onSuccess { plan ->
                    query = plan.keywords.joinToString(" ")
                    plan.days?.let { days ->
                        timeRange = when {
                            days <= 7 -> 1
                            days <= 31 -> 2
                            days <= 366 -> 3
                            else -> 0
                        }
                    }
                    typeFilter = when (plan.type) {
                        "image" -> SearchTypeFilter.IMAGE
                        "video" -> SearchTypeFilter.VIDEO
                        "audio" -> SearchTypeFilter.AUDIO
                        "link" -> SearchTypeFilter.LINK
                        "attachment" -> SearchTypeFilter.ATTACHMENT
                        "untagged" -> SearchTypeFilter.UNTAGGED
                        else -> SearchTypeFilter.ALL
                    }
                    thisDayOnly = false
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.find_ai_understanding, plan.explanation)
                    )
                }
                .onFailure {
                    snackbarHostState.showSnackbar(
                        it.message ?: context.getString(R.string.ai_failed)
                    )
                }
            aiLoading = false
        }
    }

    LaunchedEffect(Unit) {
        memosViewModel.loadTags()
    }

    val hasQuery = query.isNotBlank()
    val hasFilter = typeFilter != SearchTypeFilter.ALL || thisDayOnly ||
        timeRange != TimeRangeFilter.ALL.ordinal

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ① 搜索框 + 取消
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlomoSearchField(
                        value = query,
                        onValueChange = { query = it },
                        onFilterClick = { showFilterSheet = true },
                        filterActive = hasFilter,
                        focusRequester = focusRequester,
                        keyboardController = keyboardController,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = R.string.cancel.string,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { cancel() }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                // ② 快捷搜索：2 行 × 3 列白块
                if (!hasQuery && !hasFilter) {
                    Text(
                        text = R.string.quick_search.string,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, top = 22.dp, bottom = 12.dp)
                    )
                    val items = QuickSearch.entries
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEach { item ->
                                    QuickSearchChip(
                                        item = item,
                                        modifier = Modifier.weight(1f),
                                        onClick = { selectQuick(item) }
                                    )
                                }
                            }
                        }
                    }
                }

                // ③ 结果
                if (hasQuery || hasFilter) {
                    val today = LocalDate.now()
                    val zone = ZoneId.systemDefault()
                    MemosList(
                        contentPadding = PaddingValues(0.dp),
                        // 底部那颗 Agent 胶囊是浮在列表上的，末尾留出它的高度
                        additionalBottomPadding = 72.dp,
                        searchString = query.ifBlank { null },
                        timeRangeStart = TimeRangeFilter.entries[timeRange].startInstant(),
                        typeFilter = typeFilter,
                        showDayHeaders = false,
                        predicate = if (thisDayOnly) {
                            { memo ->
                                val date = memo.date.atZone(zone).toLocalDate()
                                date.monthValue == today.monthValue &&
                                    date.dayOfMonth == today.dayOfMonth
                            }
                        } else {
                            null
                        },
                        onTagClick = { tag ->
                            navController.navigate("${RouteName.TAG}/${URLEncoder.encode(tag, "UTF-8")}") {
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }

            // ④ 用 Agent 找笔记
            AgentFindPill(
                loading = aiLoading,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
                onClick = {
                    keyboardController?.hide()
                    if (hasQuery) {
                        runAgentSearch(query)
                    } else {
                        showAgentSheet = true
                    }
                }
            )
        }
    }

    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = null,
        ) {
            SearchFilterSheet(
                timeRange = timeRange,
                onTimeRangeChange = { timeRange = it },
                typeFilter = typeFilter,
                onTypeChange = { typeFilter = it },
                onReset = {
                    timeRange = TimeRangeFilter.ALL.ordinal
                    typeFilter = SearchTypeFilter.ALL
                    thisDayOnly = false
                },
            )
        }
    }

    if (showAgentSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAgentSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = null,
        ) {
            AgentSearchSheet(
                onSubmit = { runAgentSearch(it) },
            )
        }
    }

    LaunchedEffect(Unit) {
        delay(250)
        focusRequester.requestFocus()
    }
}

/** 实心灰胶囊输入框：放大镜在左、筛选在右，无描边、无指示线。 */
@Composable
private fun FlomoSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onFilterClick: () -> Unit,
    filterActive: Boolean,
    focusRequester: FocusRequester,
    keyboardController: androidx.compose.ui.platform.SoftwareKeyboardController?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.flomo_ic_lucide_search),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    text = R.string.search.string,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onFilterClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_tune),
                contentDescription = R.string.search_filter_title.string,
                modifier = Modifier.size(18.dp),
                tint = if (filterActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

/** 快捷搜索白块：44dp 高、12dp 圆角、图标 18 + 8 + 14sp。 */
@Composable
private fun QuickSearchChip(
    item: QuickSearch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(item.iconRes),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = item.labelRes.string,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 贴底浮起的「用 Agent 找笔记」胶囊。 */
@Composable
private fun AgentFindPill(
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .shadow(
                elevation = 10.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = Color(0x1F000000),
                spotColor = Color(0x1F000000)
            )
            .clip(CircleShape)
            .background(Color(0xF7FFFFFF))
            .clickable(enabled = !loading, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_home_agent),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = R.string.find_with_agent.string,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** 筛选面板：时间 + 类型两组单选块。 */
@Composable
private fun SearchFilterSheet(
    timeRange: Int,
    onTimeRangeChange: (Int) -> Unit,
    typeFilter: SearchTypeFilter,
    onTypeChange: (SearchTypeFilter) -> Unit,
    onReset: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = R.string.search_filter_title.string,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = R.string.reset.string,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onReset)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
        SheetGroupLabel(R.string.search_filter_time.string)
        FilterOptionRow {
            TimeRangeFilter.entries.forEach { filter ->
                FilterOptionChip(
                    label = filter.labelRes.string,
                    selected = timeRange == filter.ordinal,
                    onClick = { onTimeRangeChange(filter.ordinal) }
                )
            }
        }
        SheetGroupLabel(R.string.search_filter_type.string)
        FilterOptionRow {
            SearchTypeFilter.entries.forEach { filter ->
                FilterOptionChip(
                    label = filter.labelRes.string,
                    selected = typeFilter == filter,
                    onClick = { onTypeChange(filter) }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun SheetGroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 20.dp, bottom = 10.dp)
    )
}

@Composable
private fun FilterOptionRow(content: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun FilterOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        fontSize = 14.sp,
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

/** Agent 输入面板：一句话描述，交给模型翻译成关键词 + 过滤条件。 */
@Composable
private fun AgentSearchSheet(onSubmit: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_home_agent),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = R.string.agent_search_title.string,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            if (text.isEmpty()) {
                Text(
                    text = R.string.agent_search_hint.string,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = LocalTextStyle.current.copy(
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit(text) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    if (text.isBlank()) MaterialTheme.colorScheme.surfaceVariant
                    else MaterialTheme.colorScheme.primary
                )
                .clickable(enabled = text.isNotBlank()) { onSubmit(text) },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = R.string.find_with_agent.string,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = if (text.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
    }

    LaunchedEffect(Unit) {
        delay(200)
        focusRequester.requestFocus()
    }
}
