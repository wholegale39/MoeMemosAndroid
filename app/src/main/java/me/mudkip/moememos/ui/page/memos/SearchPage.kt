package me.mudkip.moememos.ui.page.memos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShapeDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchPage(navController: NavHostController) {
    var searchText by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    var timeRange by rememberSaveable { mutableIntStateOf(0) }
    var typeFilterIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedTag by rememberSaveable { mutableStateOf<String?>(null) }
    var tagMenuExpanded by rememberSaveable { mutableStateOf(false) }

    val memosViewModel = LocalMemos.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusRequester = remember { FocusRequester() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val aiStorage = remember { AiSettingsStorage(context) }
    val aiService = remember { MemoAiService() }
    val snackbarHostState = remember { SnackbarHostState() }
    var aiLoading by remember { mutableStateOf(false) }

    fun runAiSearch() {
        val query = searchText.text.trim()
        if (query.isBlank() || aiLoading) return
        aiLoading = true
        scope.launch {
            val settings = aiStorage.get()
            if (!settings.isEnabled) {
                aiLoading = false
                snackbarHostState.showSnackbar(R.string.ai_not_configured.string)
                return@launch
            }
            runCatching { aiService.planSearch(settings, query, memosViewModel.tags) }
                .onSuccess { plan ->
                    searchText = TextFieldValue(plan.keywords.joinToString(" "))
                    selectedTag = plan.tag?.takeIf { tag -> tag in memosViewModel.tags }
                    plan.days?.let { days ->
                        timeRange = when {
                            days <= 7 -> 1
                            days <= 31 -> 2
                            days <= 366 -> 3
                            else -> 0
                        }
                    }
                    typeFilterIndex = when (plan.type) {
                        "image" -> 1
                        "link" -> 2
                        "attachment" -> 3
                        "untagged" -> 4
                        else -> 0
                    }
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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.background
            ),
                title = {
                    // 原来把 OutlinedTextField 塞进 TopAppBar 的 title 里：描边 +
                    // ExtraLarge 圆角 + 返回箭头挤在框内，是标准的「表单搜索框」。
                    // flomo 的搜索是无描边的实心胶囊，返回键独立在左边。
                    TextField(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        value = searchText,
                        onValueChange = { searchText = it },
                        singleLine = true,
                        placeholder = { Text(R.string.search.string) },
                        shape = RoundedCornerShape(12.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                            cursorColor = MaterialTheme.colorScheme.primary,
                        ),
                        trailingIcon = {
                            IconButton(onClick = { runAiSearch() }, enabled = !aiLoading) {
                                if (aiLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        Icons.Outlined.AutoAwesome,
                                        contentDescription = R.string.find_with_ai.string
                                    )
                                }
                            }
                        }
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { navController.popBackStackIfLifecycleIsResumed(lifecycleOwner) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.flomo_ic_common_title_back),
                            contentDescription = R.string.back.string,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            )
        },

        content = { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "tag_filter") {
                        Box {
                            FilterChip(
                                selected = selectedTag != null,
                                onClick = { tagMenuExpanded = true },
                                label = { Text(selectedTag ?: R.string.search_tag_all.string) }
                            )
                            DropdownMenu(
                                expanded = tagMenuExpanded,
                                onDismissRequest = { tagMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(R.string.search_tag_all.string) },
                                    onClick = {
                                        selectedTag = null
                                        tagMenuExpanded = false
                                    }
                                )
                                memosViewModel.tags.forEach { tag ->
                                    DropdownMenuItem(
                                        text = { Text("#$tag") },
                                        onClick = {
                                            selectedTag = tag
                                            tagMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    items(TimeRangeFilter.entries.size) { index ->
                        val filter = TimeRangeFilter.entries[index]
                        FilterChip(
                            selected = timeRange == index,
                            onClick = { timeRange = index },
                            label = { Text(filter.labelRes.string) }
                        )
                    }
                    items(SearchTypeFilter.entries.size) { index ->
                        val filter = SearchTypeFilter.entries[index]
                        FilterChip(
                            selected = typeFilterIndex == index,
                            onClick = { typeFilterIndex = index },
                            label = { Text(filter.labelRes.string) }
                        )
                    }
                }

                MemosList(
                    contentPadding = PaddingValues(0.dp),
                    searchString = searchText.text,
                    tag = selectedTag,
                    timeRangeStart = TimeRangeFilter.entries[timeRange].startInstant(),
                    typeFilter = SearchTypeFilter.entries[typeFilterIndex],
                    onTagClick = { tag ->
                        navController.navigate("${RouteName.TAG}/${URLEncoder.encode(tag, "UTF-8")}") {
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    )

    LaunchedEffect(Unit) {
        delay(300)
        focusRequester.requestFocus()
    }
}
