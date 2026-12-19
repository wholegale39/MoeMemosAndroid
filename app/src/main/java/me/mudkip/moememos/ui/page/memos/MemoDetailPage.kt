package me.mudkip.moememos.ui.page.memos

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import com.skydoves.sandwich.ApiResponse
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.local.entity.MemoEntity
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.data.model.MemoRelation
import me.mudkip.moememos.data.service.AiRelatedMemo
import me.mudkip.moememos.data.service.AiSettingsStorage
import me.mudkip.moememos.data.service.MemoAiService
import me.mudkip.moememos.ext.icon
import me.mudkip.moememos.ext.popBackStackIfLifecycleIsResumed
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ext.titleResource
import me.mudkip.moememos.ui.component.MemoContent
import me.mudkip.moememos.ui.component.MemoShareCardDialog
import me.mudkip.moememos.ui.component.MemoActionMenu
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.util.extractCustomTags
import me.mudkip.moememos.viewmodel.LocalMemos
import me.mudkip.moememos.viewmodel.LocalUserState
import me.mudkip.moememos.viewmodel.MemosViewModel
import me.mudkip.moememos.util.MemoTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoDetailPage(
    navController: NavHostController,
    memoIdentifier: String
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val layoutDirection = LocalLayoutDirection.current
    val memosViewModel = LocalMemos.current
    val userStateViewModel = LocalUserState.current
    val currentAccount by userStateViewModel.currentAccount.collectAsState()
    val scope = rememberCoroutineScope()
    val memo = remember(memosViewModel.memos.toList(), memoIdentifier) {
        memosViewModel.memos.firstOrNull { it.identifier == memoIdentifier }
    }
    var hadMemo by rememberSaveable(memoIdentifier) { mutableStateOf(false) }

    var outgoing by remember { mutableStateOf<List<MemoEntity>>(emptyList()) }
    var backlinks by remember { mutableStateOf<List<MemoEntity>>(emptyList()) }
    var backendRelations by remember { mutableStateOf<List<MemoRelation>>(emptyList()) }
    var showAddRelation by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val aiStorage = remember { AiSettingsStorage(context) }
    val aiService = remember { MemoAiService() }
    var showActionMenu by remember { mutableStateOf(false) }
    var showShareCard by remember { mutableStateOf(false) }
    var insightLoading by remember { mutableStateOf(false) }
    var insightText by remember { mutableStateOf<String?>(null) }
    var insightError by remember { mutableStateOf<String?>(null) }
    var relatedLoading by remember { mutableStateOf(false) }
    var aiRelated by remember { mutableStateOf<List<AiRelatedMemo>>(emptyList()) }
    var relatedMessage by remember { mutableStateOf<String?>(null) }

    val notConfiguredMessage = R.string.ai_not_configured.string
    val failedMessage = R.string.ai_failed.string

    fun openInsight() {
        val target = memo ?: return
        showActionMenu = false
        insightText = null
        insightError = null
        insightLoading = true
        scope.launch {
            val settings = aiStorage.get()
            if (!settings.isEnabled) {
                insightError = notConfiguredMessage
                insightLoading = false
                return@launch
            }
            runCatching { aiService.insight(settings, target) }
                .onSuccess { insightText = it }
                .onFailure { insightError = it.message ?: failedMessage }
            insightLoading = false
        }
    }

    fun findConnections() {
        val target = memo ?: return
        showActionMenu = false
        relatedLoading = true
        relatedMessage = null
        aiRelated = emptyList()
        scope.launch {
            val settings = aiStorage.get()
            if (!settings.isEnabled) {
                relatedMessage = notConfiguredMessage
                relatedLoading = false
                return@launch
            }
            val candidates = buildRelatedCandidates(memosViewModel.memos, target)
            runCatching { aiService.related(settings, target, candidates) }
                .onSuccess { found ->
                    aiRelated = found
                    if (found.isEmpty()) relatedMessage = R.string.ai_related_empty.string
                }
                .onFailure { relatedMessage = it.message ?: failedMessage }
            relatedLoading = false
        }
    }

    LaunchedEffect(memo?.identifier) {
        when {
            memo != null -> hadMemo = true
            hadMemo -> navController.popBackStackIfLifecycleIsResumed(lifecycleOwner)
        }
    }

    LaunchedEffect(memo?.identifier) {
        val m = memo ?: return@LaunchedEffect
        outgoing = memosViewModel.getOutgoingLinks(m.identifier)
        backlinks = memosViewModel.getBacklinks(m.identifier)
        backendRelations = when (val resp = memosViewModel.getRelations(m.identifier)) {
            is ApiResponse.Success -> resp.data
            else -> emptyList()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            // flomo 详情页用的是 `com.flomo.components.CommonTitleBar`：
            // 48dp 高、背景同页面、**居中标题**（`titleGravity=center_horizontal`）、
            // 左 `ic_common_title_back`、右只有一颗 `ic_ellipsis_16`。
            // 之前这里是「返回 + AI + 分享 + ⋮」四颗并排，flomo 只留一颗省略号，
            // 其他动作全在菜单里。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .height(48.dp)
                    .padding(horizontal = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(36.dp, 48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { navController.popBackStackIfLifecycleIsResumed(lifecycleOwner) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.flomo_ic_common_title_back),
                        contentDescription = R.string.back.string,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = R.string.memo_detail_title.string,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 56.dp)
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(36.dp, 48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { showActionMenu = true }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.flomo_ic_ellipsis_16),
                        contentDescription = R.string.more.string,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                memo?.let { m ->
                    MemoActionMenu(
                        memo = m,
                        expanded = showActionMenu,
                        onDismiss = { showActionMenu = false },
                        // 锚点必须贴在右上角「…」这一侧；不给 align 时零尺寸锚点落在 Row 左端，
                        // 弹窗就偏到屏幕左边去了。
                        modifier = Modifier.align(Alignment.CenterEnd),
                        leadingItems = {
                            DropdownMenuItem(
                                text = { Text(R.string.ai_insight.string) },
                                onClick = { showActionMenu = false; openInsight() }
                            )
                            DropdownMenuItem(
                                text = { Text(R.string.ai_related.string) },
                                onClick = { showActionMenu = false; findConnections() }
                            )
                            DropdownMenuItem(
                                text = { Text(R.string.share_card.string) },
                                onClick = { showActionMenu = false; showShareCard = true }
                            )
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        if (memo == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(text = R.string.memo_not_found.string)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding)
                .padding(
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    top = innerPadding.calculateTopPadding(),
                    end = innerPadding.calculateEndPadding(layoutDirection)
                )
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier
                    .padding(start = 15.dp, top = 10.dp, end = 15.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    MemoTime.full(memo.date),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.outline
                )
                if (currentAccount !is Account.Local && memo.needsSync) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = R.string.memo_sync_pending.string,
                        modifier = Modifier
                            .padding(start = 5.dp)
                            .size(20.dp),
                    )
                }
                if (userStateViewModel.currentUser?.defaultVisibility != memo.visibility) {
                    Icon(
                        imageVector = memo.visibility.icon,
                        contentDescription = stringResource(memo.visibility.titleResource),
                        modifier = Modifier
                            .padding(start = 5.dp)
                            .size(20.dp)
                    )
                }
            }

            MemoContent(
                memo = memo,
                selectable = true,
                checkboxChange = { checked, startOffset, endOffset ->
                    scope.launch {
                        var text = memo.content.substring(startOffset, endOffset)
                        text = if (checked) {
                            text.replace("[ ]", "[x]")
                        } else {
                            text.replace("[x]", "[ ]")
                        }
                        memosViewModel.editMemo(
                            memo.identifier,
                            memo.content.replaceRange(startOffset, endOffset, text),
                            memo.resources,
                            memo.visibility
                        )
                    }
                }
            )

            RelationSection(
                memosViewModel = memosViewModel,
                outgoing = outgoing,
                backlinks = backlinks,
                backendRelations = backendRelations,
                onNavigateToMemo = { targetIdentifier ->
                    navController.navigate("${RouteName.MEMO_DETAIL}?memoId=${Uri.encode(targetIdentifier)}") {
                        launchSingleTop = true
                    }
                },
                onAddRelation = { showAddRelation = true }
            )

            AiConnectionsSection(
                loading = relatedLoading,
                message = relatedMessage,
                items = aiRelated,
                memos = memosViewModel.memos,
                onNavigateToMemo = { targetIdentifier ->
                    navController.navigate("${RouteName.MEMO_DETAIL}?memoId=${Uri.encode(targetIdentifier)}") {
                        launchSingleTop = true
                    }
                }
            )

            Spacer(modifier = Modifier.height(innerPadding.calculateBottomPadding()))
        }

        if (showShareCard && memo != null) {
            MemoShareCardDialog(memo = memo, onDismiss = { showShareCard = false })
        }

        if (insightLoading || insightText != null || insightError != null) {
            AlertDialog(
                onDismissRequest = {
                    if (!insightLoading) {
                        insightText = null
                        insightError = null
                    }
                },
                title = { Text(R.string.ai_insight_title.string) },
                text = {
                    if (insightLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = R.string.ai_thinking.string,
                                modifier = Modifier.padding(start = 10.dp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else if (insightText != null) {
                        Text(text = insightText.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text(
                            text = insightError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !insightLoading,
                        onClick = {
                            insightText = null
                            insightError = null
                        }
                    ) {
                        Text(R.string.close.string)
                    }
                }
            )
        }

        if (showAddRelation && memo != null) {
            AddRelationDialog(
                memosViewModel = memosViewModel,
                currentMemoIdentifier = memo.identifier,
                onDismiss = { showAddRelation = false },
                onAdded = { targetIdentifier ->
                    showAddRelation = false
                    outgoing = memosViewModel.getOutgoingLinks(memo.identifier)
                    backendRelations = when (val resp = memosViewModel.getRelations(memo.identifier)) {
                        is ApiResponse.Success -> resp.data
                        else -> emptyList()
                    }
                }
            )
        }
    }
}

@Composable
private fun RelationSection(
    memosViewModel: MemosViewModel,
    outgoing: List<MemoEntity>,
    backlinks: List<MemoEntity>,
    backendRelations: List<MemoRelation>,
    onNavigateToMemo: (String) -> Unit,
    onAddRelation: () -> Unit
) {
    val relatedMemos = remember(outgoing, backendRelations, memosViewModel.memos) {
        val fromContent = outgoing
        val fromBackend = backendRelations.mapNotNull { rel ->
            memosViewModel.memos.firstOrNull { m ->
                !m.remoteId.isNullOrBlank() && (
                    m.remoteId == rel.relatedMemoName ||
                    m.remoteId == "memos/${rel.relatedMemoName}" ||
                    m.remoteId.endsWith("/${rel.relatedMemoName}") ||
                    m.remoteId.substringAfterLast('/') == rel.relatedMemoName.substringAfterLast('/')
                )
            }
        }
        (fromContent + fromBackend).distinctBy { it.identifier }
    }

    HorizontalDivider(modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))

    Text(
        text = R.string.related_memos.string,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(start = 15.dp, end = 15.dp, bottom = 4.dp)
    )

    if (relatedMemos.isEmpty()) {
        Text(
            text = R.string.no_relations.string,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(start = 15.dp, end = 15.dp, bottom = 8.dp)
        )
    } else {
        relatedMemos.forEach { related ->
            RelationRow(memo = related) { onNavigateToMemo(related.identifier) }
        }
    }

    if (backlinks.isNotEmpty()) {
        Text(
            text = R.string.backlinks.string,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(start = 15.dp, end = 15.dp, top = 8.dp, bottom = 4.dp)
        )
        backlinks.forEach { back ->
            RelationRow(memo = back) { onNavigateToMemo(back.identifier) }
        }
    }

    TextButton(
        onClick = onAddRelation,
        modifier = Modifier.padding(start = 8.dp, end = 15.dp, bottom = 8.dp)
    ) {
        Text(R.string.add_relation.string)
    }
}

@Composable
private fun RelationRow(memo: MemoEntity, onClick: () -> Unit) {
    val preview = (memo.content.lineSequence().firstOrNull()?.trim()?.take(80)) ?: R.string.memo.string
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 15.dp, end = 15.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = preview,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun AddRelationDialog(
    memosViewModel: MemosViewModel,
    currentMemoIdentifier: String,
    onDismiss: () -> Unit,
    onAdded: suspend (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val candidates = remember(memosViewModel.memos) {
        memosViewModel.memos.filter { it.identifier != currentMemoIdentifier && !it.remoteId.isNullOrBlank() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(R.string.close.string) } },
        title = { Text(R.string.add_relation.string) },
        text = {
            if (candidates.isEmpty()) {
                Text(R.string.no_memos.string)
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(candidates.size, key = { index -> candidates[index].identifier }) { index ->
                        val candidate = candidates[index]
                        val preview = (candidate.content.lineSequence().firstOrNull()?.trim()?.take(60)) ?: R.string.memo.string
                        Text(
                            text = preview,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        memosViewModel.addRelation(currentMemoIdentifier, candidate.identifier)
                                        onAdded(candidate.identifier)
                                    }
                                }
                                .padding(vertical = 10.dp)
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    )
}

/**
 * Section that renders the memos the model found connected to this one, each with the
 * model's one-line reason. Hidden until a search has been attempted.
 */
@Composable
private fun AiConnectionsSection(
    loading: Boolean,
    message: String?,
    items: List<AiRelatedMemo>,
    memos: List<MemoEntity>,
    onNavigateToMemo: (String) -> Unit
) {
    if (!loading && message == null && items.isEmpty()) return

    HorizontalDivider(modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))

    Text(
        text = R.string.ai_related_title.string,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(start = 15.dp, end = 15.dp, bottom = 4.dp)
    )

    if (loading) {
        Row(
            modifier = Modifier.padding(start = 15.dp, end = 15.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Text(
                text = R.string.ai_thinking.string,
                modifier = Modifier.padding(start = 10.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
        return
    }

    if (items.isEmpty()) {
        Text(
            text = message.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(start = 15.dp, end = 15.dp, bottom = 8.dp)
        )
        return
    }

    items.forEach { item ->
        val entity = memos.firstOrNull { candidate ->
            val target = item.memo.remoteId ?: return@firstOrNull false
            candidate.remoteId == target || candidate.identifier == item.memo.remoteId
        }
        RelationRow(
            memo = entity ?: return@forEach,
            onClick = { onNavigateToMemo(entity.identifier) }
        )
        if (item.reason.isNotBlank()) {
            Text(
                text = item.reason,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(start = 15.dp, end = 15.dp, bottom = 4.dp)
            )
        }
    }
}

/**
 * Picks the candidate pool handed to the model: memos sharing tags with the current one
 * first, then the most recent ones. Bounded so the prompt stays small.
 */
private fun buildRelatedCandidates(
    all: List<MemoEntity>,
    current: MemoEntity
): List<MemoEntity> {
    val currentTags = extractCustomTags(current.content).toSet()
    return all.asSequence()
        .filter {
            it.identifier != current.identifier &&
                !it.remoteId.isNullOrBlank() &&
                it.content.isNotBlank()
        }
        .map { candidate ->
            candidate to extractCustomTags(candidate.content).count { tag -> tag in currentTags }
        }
        .sortedWith(
            compareByDescending<Pair<MemoEntity, Int>> { it.second }
                .thenByDescending { it.first.date }
        )
        .take(40)
        .map { it.first }
        .toList()
}
