package me.mudkip.moememos.ui.component

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PinDrop
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skydoves.sandwich.suspendOnSuccess
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.local.entity.MemoEntity
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.data.service.AiSettingsStorage
import me.mudkip.moememos.data.service.MemoAiService
import me.mudkip.moememos.data.model.MemoEditGesture
import me.mudkip.moememos.ext.icon
import me.mudkip.moememos.ext.memoSourceLabelRes
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ext.titleResource
import me.mudkip.moememos.ui.page.common.LocalRootNavController
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.viewmodel.LocalMemos
import me.mudkip.moememos.viewmodel.LocalUserState
import me.mudkip.moememos.util.MemoTime
import me.mudkip.moememos.util.extractCustomTags
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * flomo 卡片。
 *
 * 这一版把右上角常驻的「⋮」**去掉了**：flomo 的卡片上没有任何按钮，
 * 操作全部来自长按。留一个 32dp 的圆点在每条卡片右上角，是 M3 列表的写法，
 * 也是之前怎么看都不像 flomo 的原因之一。
 *
 * 长按弹的是同一套动作（置顶/编辑/分享/复制/归档/删除），只是入口从「点按钮」
 * 换成「长按卡片」。
 */
@Composable
fun MemosCard(
    memo: MemoEntity,
    onClick: (MemoEntity) -> Unit,
    editGesture: MemoEditGesture = MemoEditGesture.NONE,
    previewMode: Boolean = false,
    showSyncStatus: Boolean = false,
    showMemoSource: Boolean = false,
    memoSource: String? = null,
    onTagClick: ((String) -> Unit)? = null
) {
    val memosViewModel = LocalMemos.current
    val rootNavController = LocalRootNavController.current
    val scope = rememberCoroutineScope()

    var menuExpanded by remember { mutableStateOf(false) }

    // flomo 首页卡片：左右各 12dp（真机实测卡片白底 x=42..1277px），
    // 卡片之间 10dp 由列表的 verticalArrangement 负责（首条卡片顶到列表顶部，无额外留白）。
    val cardModifier = Modifier
        .padding(horizontal = 12.dp)
        .fillMaxWidth()
        .combinedClickable(
            onClick = {
                if (editGesture == MemoEditGesture.SINGLE) {
                    rootNavController.navigate("${RouteName.EDIT}?memoId=${memo.identifier}")
                } else {
                    onClick(memo)
                }
            },
            // 长按 = flomo 的操作入口（flomo 原生是进入多选，这里先给动作菜单）
            onLongClick = { menuExpanded = true },
            onDoubleClick = if (editGesture == MemoEditGesture.DOUBLE) {
                {
                    rootNavController.navigate("${RouteName.EDIT}?memoId=${memo.identifier}")
                }
            } else {
                null
            }
        )

    Box {
        Card(
            modifier = cardModifier,
            // dimen/cornerRadiusLarge = 12dp，flomo 的 drawable/bg_card 就是 solid + corners 12dp，
            // 没有描边也没有阴影。
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            // 置顶才描边，普通卡片靠背景层次区分（页面 #F9F9F9 / 卡片 #FFFFFF）
            border = if (memo.pinned) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            } else {
                null
            }
        ) {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                // flomo 真机实测：card_header 高 28dp（98px），左右 12dp，垂直居中日期；
                // 日期 14sp/17sp（墨迹宽 351px ≈ 100dp），色 #9D9D9D。
                Row(
                    modifier = Modifier
                        .padding(start = 12.dp, end = 12.dp)
                        .fillMaxWidth()
                        .height(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        MemoTime.stamp(memo.date),
                        fontSize = 14.sp,
                        lineHeight = 17.sp,
                        color = Color(0xFF9D9D9D)
                    )
                    if (showMemoSource) {
                        Text(
                            text = stringResource(memoSourceLabelRes(memoSource ?: "remote")),
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = Color(0xFFB5B5B5),
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                    if (showSyncStatus && memo.needsSync) {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = R.string.memo_sync_pending.string,
                            modifier = Modifier
                                .padding(start = 5.dp)
                                .size(20.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    if (LocalUserState.current.currentUser?.defaultVisibility != memo.visibility) {
                        Icon(
                            memo.visibility.icon,
                            contentDescription = stringResource(memo.visibility.titleResource),
                            modifier = Modifier
                                .padding(start = 5.dp)
                                .size(20.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    // flomo 卡片右上角确实有一个 16dp 的「…」，点开是同一套动作菜单。
                    // 之前那版把它当成「M3 列表才有的东西」删掉了，是看漏了：
                    // flomo 卡片没有任何常驻按钮，但「…」是例外。
                    Box(
                        modifier = Modifier
                            .size(width = 31.dp, height = 28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { menuExpanded = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.flomo_ic_ellipsis_16),
                            contentDescription = R.string.more.string,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // 菜单挂在「…」这个 Box 上，锚点就是那枚 16dp 图标：
                        // 弹层贴着卡片右上角出现，而不是飘到整张卡片的下方。
                        MemoActionMenu(
                            memo = memo,
                            expanded = menuExpanded,
                            onDismiss = { menuExpanded = false }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                MemoContent(
                    memo,
                    previewMode = previewMode,
                    horizontalPadding = 12.dp,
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
                    },
                    onViewMore = {
                        onClick(memo)
                    },
                    onTagClick = onTagClick,
                    onOpenOriginal = { onClick(memo) }
                )
            }
        }

    }
}

/**
 * 单条笔记的动作菜单，对应 flomo 卡片右上角 `ic_ellipsis_16` 弹出的那张面板。
 *
 * 结构照截图的实测比例：
 *
 * | 区块 | 内容 |
 * |---|---|
 * | 顶部三键 | 分享 / 编辑 / 复制，20dp 图标 + 11sp 文字，下方 1dp 分隔线 |
 * | 动作列表 | 置顶、AI 洞察、相关笔记、查看详情、复制链接、归档、删除（红） |
 * | 底部信息 | 字数统计 / 创建时间 / 最后编辑，12sp 灰字 |
 *
 * 面板宽 248dp、20dp 圆角、白底，行高 44dp、15sp。
 *
 * flomo 原菜单还有「加入浮窗」「历史版本」「批注」三项：本站没有浮窗速记，
 * memos 服务端也没有版本与批注的接口 —— 与其摆三个点了没反应的入口，
 * 不如不放，这也是「页面像」和「功能一致」的区别。
 */
@Composable
fun MemoActionMenu(
    memo: MemoEntity,
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    leadingItems: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val context = LocalContext.current
    val clipboardManager = context.getSystemService(ClipboardManager::class.java)
    val memosViewModel = LocalMemos.current
    val userStateViewModel = LocalUserState.current
    val currentAccount by userStateViewModel.currentAccount.collectAsState()
    val rootNavController = LocalRootNavController.current
    val scope = rememberCoroutineScope()
    var showDeleteDialog by remember { mutableStateOf(false) }
    val memoLabel = stringResource(R.string.memo)

    // 「AI 洞察」沿用详情页那套单条笔记的洞察（MemoAiService.insight），
    // 不跳去整页的聚合洞察——同一个入口在两个地方必须是同一个行为。
    val aiStorage = remember { AiSettingsStorage(context) }
    val aiService = remember { MemoAiService() }
    var insightLoading by remember { mutableStateOf(false) }
    var insightText by remember { mutableStateOf<String?>(null) }
    var insightError by remember { mutableStateOf<String?>(null) }
    val notConfiguredMessage = R.string.ai_not_configured.string
    val failedMessage = R.string.ai_failed.string

    fun openInsight() {
        onDismiss()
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
            runCatching { aiService.insight(settings, memo) }
                .onSuccess { insightText = it }
                .onFailure { insightError = it.message ?: failedMessage }
            insightLoading = false
        }
    }

    // flomo 的「相关笔记」是按内容找相似；本站没有向量检索，
    // 退一步用第一条标签进标签页，没有标签就进搜索页，至少不是一个死入口。
    val firstTag = remember(memo.content) { extractCustomTags(memo.content).firstOrNull() }

    Box(modifier = modifier) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.width(248.dp),
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
        ) {
            // 顶部三键
            Row(modifier = Modifier.fillMaxWidth()) {
                MenuIconAction(
                    icon = Icons.Outlined.Share,
                    label = R.string.share.string,
                    modifier = Modifier.weight(1f)
                ) {
                    onDismiss()
                    val sendIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_TEXT, memo.content)
                        type = "text/plain"
                    }
                    context.startActivity(Intent.createChooser(sendIntent, null))
                }
                MenuIconAction(
                    icon = Icons.Outlined.Edit,
                    label = R.string.edit.string,
                    modifier = Modifier.weight(1f)
                ) {
                    onDismiss()
                    rootNavController.navigate("${RouteName.EDIT}?memoId=${Uri.encode(memo.identifier)}")
                }
                MenuIconAction(
                    icon = Icons.Outlined.ContentCopy,
                    label = R.string.copy.string,
                    modifier = Modifier.weight(1f)
                ) {
                    clipboardManager?.setPrimaryClip(
                        ClipData.newPlainText(memoLabel, memo.content)
                    )
                    onDismiss()
                }
            }
            HorizontalDivider(color = MenuDividerColor)

            leadingItems?.invoke(this)

            MenuTextItem(
                text = if (memo.pinned) R.string.unpin.string else R.string.pin.string
            ) {
                onDismiss()
                scope.launch {
                    memosViewModel.updateMemoPinned(memo.identifier, !memo.pinned)
                }
            }

            MenuTextItem(text = R.string.menu_ai_insight.string, onClick = { openInsight() })

            MenuTextItem(text = R.string.menu_related_memos.string) {
                onDismiss()
                if (firstTag != null) {
                    rootNavController.navigate("${RouteName.TAG}/${Uri.encode(firstTag, "UTF-8")}")
                } else {
                    rootNavController.navigate(RouteName.SEARCH)
                }
            }

            MenuTextItem(text = R.string.menu_view_detail.string) {
                onDismiss()
                rootNavController.navigate(
                    "${RouteName.MEMO_DETAIL}?memoId=${Uri.encode(memo.identifier)}"
                ) { launchSingleTop = true }
            }

            if (currentAccount !is Account.Local) {
                MenuTextItem(text = R.string.copy_link.string) {
                    onDismiss()
                    memosViewModel.host.value?.let { host ->
                        val memoUrl = "$host/${memo.remoteId ?: memo.identifier}"
                        val sendIntent = Intent().apply {
                            action = Intent.ACTION_SEND
                            putExtra(Intent.EXTRA_TEXT, memoUrl)
                            type = "text/plain"
                        }
                        context.startActivity(Intent.createChooser(sendIntent, null))
                    }
                }
            }

            MenuTextItem(text = R.string.archive.string) {
                onDismiss()
                scope.launch {
                    memosViewModel.archiveMemo(memo.identifier)
                }
            }

            MenuTextItem(text = R.string.delete.string, danger = true) {
                showDeleteDialog = true
                onDismiss()
            }

            HorizontalDivider(color = MenuDividerColor)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                val wordCount = remember(memo.content) {
                    memo.content.count { !it.isWhitespace() }
                }
                MenuStatLine(R.string.menu_word_count.string, wordCount.toString())
                Spacer(modifier = Modifier.size(6.dp))
                MenuStatLine(
                    R.string.menu_created_at.string,
                    MENU_TIME_FORMAT.format(memo.date.atZone(ZoneId.systemDefault()))
                )
                Spacer(modifier = Modifier.size(6.dp))
                MenuStatLine(
                    R.string.menu_last_edited.string,
                    MENU_TIME_FORMAT.format(memo.lastModified.atZone(ZoneId.systemDefault()))
                )
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(R.string.delete_this_memo.string) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            memosViewModel.deleteMemo(memo.identifier).suspendOnSuccess {
                                showDeleteDialog = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(R.string.confirm.string)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                    }
                ) {
                    Text(R.string.cancel.string)
                }
            }
        )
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
                    Text(
                        text = insightText.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium
                    )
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
}

/** flomo 菜单里的分隔线很淡，接近 `lineLight`。 */
private val MenuDividerColor = Color(0x142E2E2E)

/** flomo 的删除色 `color/flomo_red` = #E47571。 */
private val MenuDangerColor = Color(0xFFE47571)

private val MENU_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/** 顶部三键之一：20dp 图标 + 5dp 间距 + 11sp 文字，整块 64dp 高。 */
@Composable
private fun MenuIconAction(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .height(64.dp)
            .noRippleClick(onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/** 列表里的一行：只有文字，没有图标（flomo 这张菜单就是这么素的）。 */
@Composable
private fun MenuTextItem(
    text: String,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .noRippleClick(onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            color = if (danger) MenuDangerColor else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun MenuStatLine(label: String, value: String) {
    Text(
        text = "$label：$value",
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1
    )
}
