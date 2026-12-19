package me.mudkip.moememos.ui.page.memos

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import me.mudkip.moememos.ext.memoSourceLabelRes
import me.mudkip.moememos.ext.recordMemoSource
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.skydoves.sandwich.ApiResponse
import kotlinx.coroutines.launch
import me.mudkip.moememos.ext.settingsDataStore
import me.mudkip.moememos.R
import me.mudkip.moememos.MoeMemosFileProvider
import me.mudkip.moememos.data.local.entity.ResourceEntity
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.ext.getErrorMessage
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.component.ComposerAttachmentKind
import me.mudkip.moememos.ui.component.FlomoAttachmentSheet
import me.mudkip.moememos.ui.component.FlomoComposerBar
import me.mudkip.moememos.ui.component.FlomoComposerSheet
import me.mudkip.moememos.ui.component.FlomoHomeTopBar
import me.mudkip.moememos.ui.component.FlomoFeatureBar
import me.mudkip.moememos.ui.component.FlomoFeatureEntry
import me.mudkip.moememos.ui.component.SyncStatusBadge
import me.mudkip.moememos.ui.component.VoiceRecordSheet
import me.mudkip.moememos.ui.page.common.LocalRootNavController
import me.mudkip.moememos.ui.component.FlomoReviewMarks
import me.mudkip.moememos.ui.component.HomeEmptyState
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.ui.util.PickMultipleImagesContract
import me.mudkip.moememos.util.extractCustomTags
import me.mudkip.moememos.viewmodel.LocalMemos
import me.mudkip.moememos.viewmodel.LocalUserState
import me.mudkip.moememos.viewmodel.ManualSyncResult
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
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
    // 偏好设置里的首页开关 / 来源显示 / 排序 / 来源筛选
    val appSettings by context.settingsDataStore.data.collectAsState(initial = me.mudkip.moememos.data.model.Settings())
    var showSortDialog by remember { mutableStateOf(false) }
    var showSourceFilterDialog by remember { mutableStateOf(false) }

    // 发笔记弹层。flomo 的入口是「底部弹层」而不是整屏编辑页：
    // 弹层只处理一句纯文本 + 图片/视频/附件（工具条四个入口）。
    var showComposer by remember { mutableStateOf(false) }
    var composerText by remember { mutableStateOf(TextFieldValue()) }
    var composerSending by remember { mutableStateOf(false) }

    // 「+」拉起的添加面板；选完的东西先挂在 pendingResources 上，再进弹层补文字。
    var showAttachSheet by remember { mutableStateOf(false) }
    var uploadsInFlight by remember { mutableIntStateOf(0) }
    val pendingResources = remember { mutableStateListOf<ResourceEntity>() }

    // 本机录音（flomo 的语音笔记），录完直接落成一条带音频的笔记。
    var showVoice by remember { mutableStateOf(false) }

    // flomo 顶部那排白胶囊是**功能入口**，不是筛选 tab。实测 id：
    // appBarInsightLayout / appBarReviewLayout / appBarRandomWalkLayout，
    // 图标是 ic_scroll_insight / ic_scroll_review / icon_random_walk。
    // 会员那个入口（freeMembershipRedDot）这个 app 没有对应能力，去掉了。
    // flomo 5.7.0 首页真机三枚胶囊均无红点（每日回顾那枚只是试用标记，
    // 普通账号不显示）；这里也不画点，保持胶囊宽度 110dp 与原版一致。
    val entries = buildList {
        if (appSettings.homeShowInsightEntry) {
            add(FlomoFeatureEntry(R.string.insight_title.string, R.drawable.flomo_ic_scroll_insight))
        }
        add(FlomoFeatureEntry(R.string.daily_review.string, R.drawable.flomo_ic_scroll_review))
        add(FlomoFeatureEntry(R.string.random_walk.string, R.drawable.flomo_icon_random_walk))
    }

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

    // 把选中的文件传上去，挂到待发送列表里；传完直接进弹层写文字。
    fun uploadPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        uploadsInFlight += uris.size
        scope.launch {
            uris.take(MaxHomeAttachments).forEach { originalUri ->
                val mime = context.contentResolver.getType(originalUri) ?: "application/octet-stream"
                val name = queryDisplayName(context, originalUri)
                    ?: "attachment_${System.currentTimeMillis()}"
                // 相机原图先压缩（长边 2048、JPEG 86、EXIF 摆正）再上传：拍完照能马上看到附件。
                val uploadUri = if (mime.startsWith("image/")) {
                    me.mudkip.moememos.util.compressImageForUpload(context, originalUri)
                } else {
                    originalUri
                }
                when (val result = memosViewModel.uploadAttachment(name, mime, uploadUri)) {
                    is ApiResponse.Success -> pendingResources.add(result.data)
                    else -> syncAlert = HomeSyncAlert.Failed(
                        R.string.composer_upload_failed.string.format(result.getErrorMessage())
                    )
                }
                uploadsInFlight -= 1
            }
            uploadsInFlight = 0
            showComposer = true
        }
    }

    val pickPhotos = rememberLauncherForActivityResult(
        PickMultipleImagesContract(MaxHomeAttachments)
    ) { uris -> uploadPicked(uris) }

    val pickVideos = rememberLauncherForActivityResult(
        PickMultipleImagesContract(MaxHomeAttachments, "video/*")
    ) { uris -> uploadPicked(uris) }

    val pickFile = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        uri?.let { uploadPicked(listOf(it)) }
    }

    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val takePhoto = rememberLauncherForActivityResult(TakePicture()) { success ->
        if (success) cameraUri?.let { uploadPicked(listOf(it)) }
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
                    // 顶栏名字固定显示 memos（跟侧边栏一致，不再回退成 Moe Memos）
                    title = "memos",
                    // flomo 点「flomo ⌄」弹菜单：排序方式 / 笔记来源（下拉小三角）
                    titleMenu = { dismiss ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = R.string.home_menu_sort.string,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF2E2E2E)
                                    )
                                    Text(
                                        text = if (appSettings.memoSortOrder == 0) {
                                            R.string.home_menu_sort_newest.string
                                        } else {
                                            R.string.home_menu_sort_oldest.string
                                        },
                                        fontSize = 12.sp,
                                        color = Color(0xFF9D9D9D)
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.flomo_ic_main_op_sort),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = Color(0xFF2E2E2E)
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.flomo_ic_arrow_right),
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = Color(0xFFB5B5B5)
                                )
                            },
                            onClick = {
                                dismiss()
                                showSortDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = R.string.home_menu_source.string,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF2E2E2E)
                                    )
                                    Text(
                                        text = if (appSettings.memoSourceFilter == "all") {
                                            R.string.home_menu_source_all.string
                                        } else {
                                            stringResource(memoSourceLabelRes(appSettings.memoSourceFilter))
                                        },
                                        fontSize = 12.sp,
                                        color = Color(0xFF9D9D9D)
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.flomo_ic_tune),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = Color(0xFF2E2E2E)
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.flomo_ic_arrow_right),
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = Color(0xFFB5B5B5)
                                )
                            },
                            onClick = {
                                dismiss()
                                showSourceFilterDialog = true
                            }
                        )
                    },
                    // flomo 顶栏右侧只有一枚搜索。这里也不放同步按钮：
                    // 同步仍然可用（下拉刷新 + 详情页），但不在标题行抢位置。
                )
                if (appSettings.homeShowShortcuts) {
                    FlomoFeatureBar(
                        entries = entries,
                        onEntryClick = { index ->
                            when (entries.getOrNull(index)?.iconRes) {
                                R.drawable.flomo_ic_scroll_insight -> navController.navigate(RouteName.AI_INSIGHT)
                                R.drawable.flomo_ic_scroll_review -> {
                                    FlomoReviewMarks.markReviewedToday(context)
                                    navController.navigate(RouteName.DAILY_REVIEW)
                                }
                                else -> navController.navigate(RouteName.RANDOM_WALK)
                            }
                        }
                    )
                }
            }
        },

        // 点胶囊 → 发笔记弹层；左侧「+」→ 拍照/相册/视频/文件；
        // 麦克风（或长按胶囊）→ 本机录音；最右边那颗圆点是拇指位的同一弹层入口。
        bottomBar = {
            if (appSettings.homeShowInputBar) {
                FlomoComposerBar(
                    hint = R.string.composer_hint_home.string,
                    onOpen = { showComposer = true },
                    onAdd = { showAttachSheet = true },
                    onMic = { showVoice = true },
                    onQuick = { navController.navigate(RouteName.AI_INSIGHT) },
                )
            }
        },

        content = { innerPadding ->
            MemosList(
                lazyListState = listState,
                contentPadding = innerPadding,
                additionalBottomPadding = if (appSettings.homeShowInputBar) MemoListComposerAvoidancePadding else 0.dp,
                typeFilter = SearchTypeFilter.ALL,
                sortOrder = appSettings.memoSortOrder,
                sourceFilter = appSettings.memoSourceFilter,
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
            onDismissRequest = {
                // 没发出去就把待发送的附件丢掉，免得下次打开时「凭空」多出旧图
                showComposer = false
                pendingResources.clear()
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = null,
        ) {
            FlomoComposerSheet(
                value = composerText,
                onValueChange = { composerText = it },
                // 只有图片没文字也能发（flomo 允许一条纯图片/纯语音的记录）
                canSend = (composerText.text.isNotBlank() || pendingResources.isNotEmpty()) &&
                    !composerSending && uploadsInFlight == 0,
                attachments = pendingResources.toList(),
                onRemoveAttachment = { resource -> pendingResources.removeAll { it.identifier == resource.identifier } },
                onPickImages = { pickPhotos.launch(Unit) },
                onPickVideos = { pickVideos.launch(Unit) },
                onPickFile = { pickFile.launch(arrayOf("*/*")) },
                // 悬浮格式条上的相机：直接起系统相机，拍完进附件条
                onTakePhoto = {
                    runCatching {
                        val uri = MoeMemosFileProvider.getImageUri(context)
                        cameraUri = uri
                        takePhoto.launch(uri)
                    }.onFailure {
                        syncAlert = HomeSyncAlert.Failed(it.localizedMessage.orEmpty())
                    }
                },
                // 「…」里的完整编辑器：memos 整屏编辑页（可见性 / 待办 / AI 润色都在那边）
                onOpenFullEditor = {
                    showComposer = false
                    pendingResources.clear()
                    rootNavController.navigate(RouteName.INPUT)
                },
                onSend = {
                    val content = composerText.text.trim()
                    val hasAttachments = pendingResources.isNotEmpty()
                    if ((content.isNotEmpty() || hasAttachments) && !composerSending) {
                        composerSending = true
                        scope.launch {
                            val tags = extractCustomTags(content).toList()
                            val resources = pendingResources.toList()
                            val created = memosViewModel.createMemo(content, tags, resources)
                            if (created is ApiResponse.Success) {
                                context.recordMemoSource(created.data.identifier, "composer")
                            }
                            composerSending = false
                            composerText = TextFieldValue()
                            pendingResources.clear()
                            showComposer = false
                        }
                    }
                },
                onMic = {
                    // 弹层收起再录音：录音卡片是独立的一层，录完直接发一条语音笔记；
                    // 已选的图片/附件和输入的文字都留着，录完再回到弹层继续写。
                    showComposer = false
                    showVoice = true
                },
            )
        }
    }

    if (showAttachSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = null,
        ) {
            FlomoAttachmentSheet(
                onPick = { kind ->
                    showAttachSheet = false
                    when (kind) {
                        ComposerAttachmentKind.PHOTOS -> pickPhotos.launch(Unit)
                        ComposerAttachmentKind.VIDEOS -> pickVideos.launch(Unit)
                        ComposerAttachmentKind.FILE -> pickFile.launch(arrayOf("*/*"))
                        ComposerAttachmentKind.CAMERA -> {
                            runCatching {
                                val uri = MoeMemosFileProvider.getImageUri(context)
                                cameraUri = uri
                                takePhoto.launch(uri)
                            }.onFailure {
                                syncAlert = HomeSyncAlert.Failed(it.localizedMessage.orEmpty())
                            }
                        }
                    }
                }
            )
        }
    }

    if (showVoice) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showVoice = false },
            sheetState = sheetState,
            containerColor = Color.Transparent,
            scrimColor = Color(0x33000000),
            dragHandle = null,
        ) {
            VoiceRecordSheet(
                onDismiss = { showVoice = false },
                onRecorded = { voice ->
                    showVoice = false
                    scope.launch {
                        val uri = Uri.fromFile(voice.file)
                        when (val uploaded = memosViewModel.uploadAttachment(
                            filename = voice.file.name,
                            mimeType = voice.mimeType,
                            uri = uri,
                        )) {
                            is ApiResponse.Success -> {
                                // 纯语音笔记没有正文。memos 服务端会拒绝完全空白的内容，
                                // 用一个零宽空格占位：卡片上不显示文字，只有语音条。
                                val created = memosViewModel.createMemo(
                                    content = "\u200B",
                                    tags = emptyList(),
                                    resources = listOf(uploaded.data),
                                )
                                voice.file.delete()
                                if (created !is ApiResponse.Success) {
                                    syncAlert = HomeSyncAlert.Failed(created.getErrorMessage())
                                } else {
                                    context.recordMemoSource(created.data.identifier, "voice")
                                }
                                if (created is ApiResponse.Success && (pendingResources.isNotEmpty() ||
                                        composerText.text.isNotBlank())
                                ) {
                                    showComposer = true
                                }
                            }
                            else -> {
                                voice.file.delete()
                                syncAlert = HomeSyncAlert.Failed(
                                    R.string.voice_upload_failed.string
                                        .format(uploaded.getErrorMessage())
                                )
                            }
                        }
                    }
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

    if (showSortDialog) {
        AlertDialog(
            onDismissRequest = { showSortDialog = false },
            containerColor = Color.White,
            title = { Text(R.string.home_menu_sort.string, fontWeight = FontWeight.Bold, color = Color(0xFF2E2E2E)) },
            text = {
                Column {
                    listOf(
                        0 to R.string.home_menu_sort_newest,
                        1 to R.string.home_menu_sort_oldest
                    ).forEach { (value, label) ->
                        TextButton(
                            onClick = {
                                showSortDialog = false
                                scope.launch {
                                    context.settingsDataStore.updateData { it.copy(memoSortOrder = value) }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = label.string,
                                color = if (appSettings.memoSortOrder == value) Color(0xFF30CF79) else Color(0xFF2E2E2E),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSortDialog = false }) { Text(R.string.close.string) }
            }
        )
    }

    if (showSourceFilterDialog) {
        AlertDialog(
            onDismissRequest = { showSourceFilterDialog = false },
            containerColor = Color.White,
            title = { Text(R.string.home_menu_source.string, fontWeight = FontWeight.Bold, color = Color(0xFF2E2E2E)) },
            text = {
                Column {
                    listOf("all", "composer", "voice", "editor", "quick", "remote").forEach { code ->
                        TextButton(
                            onClick = {
                                showSourceFilterDialog = false
                                scope.launch {
                                    context.settingsDataStore.updateData { it.copy(memoSourceFilter = code) }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (code == "all") stringResource(R.string.home_menu_source_all) else stringResource(memoSourceLabelRes(code)),
                                color = if (appSettings.memoSourceFilter == code) Color(0xFF30CF79) else Color(0xFF2E2E2E),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSourceFilterDialog = false }) { Text(R.string.close.string) }
            }
        )
    }
}

private val MemoListComposerAvoidancePadding = 8.dp

private sealed class HomeSyncAlert {
    data class Blocked(val message: String) : HomeSyncAlert()
    data class Failed(val message: String) : HomeSyncAlert()
}

/** 一次最多带几张（flomo 相册也是这个量级；memos 上传是逐个串行的）。 */
private const val MaxHomeAttachments = 20

/** 取系统选择器里的原始文件名；取不到就让调用方生成一个。 */
private fun queryDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index < 0) null else cursor.getString(index)
            }
    }.getOrNull()
}
