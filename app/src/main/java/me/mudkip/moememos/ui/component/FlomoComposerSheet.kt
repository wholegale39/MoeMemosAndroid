package me.mudkip.moememos.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import me.mudkip.moememos.R
import me.mudkip.moememos.data.local.entity.MemoEntity
import me.mudkip.moememos.data.local.entity.ResourceEntity
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.viewmodel.LocalMemos

/**
 * 发笔记弹层（flomo 的 `activity_input` + `InputCardView`），按截图还原：
 *
 * ```
 *            ── 把手 ──
 *  现在的想法是…                          ← 17sp 占位 #BDBDBD、绿色光标 #30CF79
 *   ╭───────────────────────────────────╮
 *   │  B   U  │  @   📷  │  ↺   ↻       │  ← 悬浮格式条：46dp 高白胶囊、23dp 圆角、1dp #EFEFEF 描边
 *   ╰───────────────────────────────────╯
 *   #   🖼  │  B  ≡  │  ⋯      🎤  ➤      ← 底部工具条
 * ```
 *
 * 和上一版（只有 `# 图片 视频 附件`）相比，这版把 flomo 真实存在的两排都补齐了：
 * 输入框下方那排悬浮的「加粗 / 下划线 / @ / 相机 / 撤销 / 重做」，
 * 以及 `…`（待办、引用、分割线、完整编辑器）。视频 / 附件 / 文件收进 `…` 菜单。
 *
 * 所有格式操作都在 Markdown 上落字：B 包 `**…**`、列表加 `- `、下划线包 `<u>…</u>`。
 */
@Composable
fun FlomoComposerSheet(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onSend: () -> Unit,
    canSend: Boolean,
    modifier: Modifier = Modifier,
    attachments: List<ResourceEntity> = emptyList(),
    onRemoveAttachment: (ResourceEntity) -> Unit = {},
    onPickImages: () -> Unit = {},
    onPickVideos: () -> Unit = {},
    onPickFile: () -> Unit = {},
    onTakePhoto: () -> Unit = {},
    onMic: () -> Unit = {},
    onOpenFullEditor: () -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    val text = value.text
    val memosViewModel = LocalMemos.current
    val existingTags = memosViewModel.tags.toList()
    val allMemos = memosViewModel.memos.toList()
    val mentionLabels = remember(allMemos) {
        val map = HashMap<String, String>()
        allMemos.forEach { memo ->
            val snippet = memo.content.replace(Regex("\\s+"), " ").trim().trimStart('#').take(16)
                .ifBlank { memo.identifier.takeLast(6) }
            map[memo.identifier] = snippet
            memo.remoteId?.takeIf { it.isNotBlank() }?.let { map[it] = snippet }
        }
        map
    }
    val richTransformation = remember(mentionLabels) { ComposerRichTextTransformation(mentionLabels) }
    var mentionQuery by remember { mutableStateOf("") }
    var mentionPickerVisible by remember { mutableStateOf(false) }
    var tagPanelDismissed by remember { mutableStateOf(false) }

    // 撤销 / 重做：自己的一个小历史栈，绑定到这份草稿
    val undoStack = remember { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember { mutableStateListOf<TextFieldValue>() }

    // 实测 flomo 5.7.0：悬浮格式条默认收起，点底部工具条的「…」才展开/收起
    var formatBarVisible by remember { mutableStateOf(false) }

    fun commit(next: TextFieldValue) {
        if (next.text != value.text) {
            undoStack.add(value)
            if (undoStack.size > 60) undoStack.removeAt(0)
            redoStack.clear()
        }
        onValueChange(next)
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.add(value)
        onValueChange(previous)
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.add(value)
        onValueChange(next)
    }

    // 光标前正在输入的标签（# 后面的部分），用来驱动标签候选面板
    val activeTagQuery: String? = remember(value.text, value.selection) {
        val cursor = value.selection.min.coerceIn(0, value.text.length)
        val before = value.text.substring(0, cursor)
        Regex("#([^#\\s]*)$").find(before)?.groupValues?.get(1)
    }
    val tagSuggestions = remember(activeTagQuery, existingTags) {
        val q = activeTagQuery ?: return@remember emptyList()
        if (existingTags.isEmpty()) emptyList()
        else existingTags.filter { q.isEmpty() || it.contains(q, ignoreCase = true) }.take(20)
    }
    val showTagPanel = !tagPanelDismissed && activeTagQuery != null && tagSuggestions.isNotEmpty()

    fun applyTag(tag: String) {
        val cursor = value.selection.min.coerceIn(0, value.text.length)
        val before = value.text.substring(0, cursor)
        val hash = before.lastIndexOf('#')
        if (hash >= 0) {
            val newText = value.text.substring(0, hash) + "#" + tag + " " + value.text.substring(cursor)
            tagPanelDismissed = true
            commit(TextFieldValue(newText, TextRange(hash + 1 + tag.length + 1)))
        } else {
            tagPanelDismissed = true
            commit(value.insertAtCursor("#$tag "))
        }
    }

    fun insertMention(memo: MemoEntity) {
        val target = memo.remoteId?.takeIf { it.isNotBlank() } ?: memo.identifier
        commit(value.insertAtCursor("[[$target]] "))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // 拖拽把手
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFFD9D9D9))
            )
        }

        // 输入区
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 92.dp)
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 4.dp)
        ) {
            if (text.isEmpty()) {
                Text(
                    text = stringResource(R.string.composer_placeholder),
                    fontSize = 17.sp,
                    lineHeight = 26.sp,
                    color = Color(0xFFBDBDBD)
                )
            }
            BasicTextField(
                value = value,
                onValueChange = { updated ->
                    tagPanelDismissed = false
                    commit(updated)
                },
                textStyle = LocalTextStyle.current.copy(
                    fontSize = 17.sp,
                    lineHeight = 26.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                visualTransformation = richTransformation,
                cursorBrush = SolidColor(ComposerGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 84.dp)
                    .focusRequester(focusRequester)
            )
        }

        if (attachments.isNotEmpty()) {
            AttachmentStrip(
                attachments = attachments,
                onRemove = onRemoveAttachment
            )
        }

        // 悬浮格式条：白胶囊 + 轻描边 + 轻阴影（点底部「…」展开）
        if (formatBarVisible) {
        Row(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 10.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = RoundedCornerShape(23.dp),
                    clip = false,
                    ambientColor = Color(0x14000000),
                    spotColor = Color(0x14000000)
                )
                .clip(RoundedCornerShape(23.dp))
                .background(Color.White)
                .border(1.dp, Color(0xFFEFEFEF), RoundedCornerShape(23.dp))
                .height(46.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // 第一格：文字背景色（flomo 悬条第一个是底色高亮，不是加粗；加粗在底栏 B）
            FormatBarButton(onClick = { commit(value.toggleWrap("==", "==")) }) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFFFFFFB4)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "A",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF323232),
                        modifier = Modifier.padding(horizontal = 3.dp)
                    )
                }
            }
            // 第二格：下划线（++…++）
            FormatBarButton(onClick = { commit(value.toggleWrap("++", "++")) }) {
                Text(
                    text = "U",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF323232),
                    textDecoration = TextDecoration.Underline
                )
            }
            FormatDivider()
            // 第三格：@ 关联笔记（弹窗选择/搜索）
            FormatBarButton(onClick = {
                mentionQuery = ""
                mentionPickerVisible = true
            }) {
                Text(
                    text = "@",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF323232)
                )
            }
            // 相机
            FormatBarButton(onClick = onTakePhoto) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_camera_24),
                    contentDescription = stringResource(R.string.take_photo),
                    modifier = Modifier.size(20.dp),
                    tint = Color(0xFF323232)
                )
            }
            FormatDivider()
            // 撤销
            FormatBarButton(onClick = ::undo, enabled = undoStack.isNotEmpty()) {
                Icon(
                    painter = painterResource(R.drawable.flomo_icon_undo),
                    contentDescription = stringResource(R.string.composer_undo),
                    modifier = Modifier.size(20.dp),
                    tint = if (undoStack.isNotEmpty()) Color(0xFF323232) else Color(0xFFD0D0D0)
                )
            }
            // 重做（同一枚图标水平翻转）
            FormatBarButton(onClick = ::redo, enabled = redoStack.isNotEmpty()) {
                Icon(
                    painter = painterResource(R.drawable.flomo_icon_undo),
                    contentDescription = stringResource(R.string.composer_redo),
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { scaleX = -1f },
                    tint = if (redoStack.isNotEmpty()) Color(0xFF323232) else Color(0xFFD0D0D0)
                )
            }
        }
        }

        // 标签候选面板（flomo 点 # 带出已有标签）
        if (showTagPanel) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .shadow(8.dp, RoundedCornerShape(12.dp), clip = false, ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFEFEFEF), RoundedCornerShape(12.dp))
            ) {
                LazyColumn(modifier = Modifier.heightIn(max = 208.dp)) {
                    items(tagSuggestions, key = { it }) { tag ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { applyTag(tag) }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "# $tag",
                                fontSize = 15.sp,
                                color = Color(0xFF454545),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 底部工具条
        ComposerBottomBar(
            value = value,
            commit = ::commit,
            canSend = canSend,
            formatBarVisible = formatBarVisible,
            onToggleFormat = { formatBarVisible = !formatBarVisible },
            onPickImages = onPickImages,
            onPickVideos = onPickVideos,
            onPickFile = onPickFile,
            onMic = onMic,
            onSend = onSend,
            onOpenFullEditor = onOpenFullEditor,
        )
    }

    LaunchedEffect(Unit) {
        delay(200)
        focusRequester.requestFocus()
    }

    if (mentionPickerVisible) {
        val candidates = remember(mentionQuery, allMemos) {
            val q = mentionQuery.trim()
            allMemos.asSequence()
                .filter { q.isEmpty() || it.content.contains(q, ignoreCase = true) }
                .take(30)
                .toList()
        }
        AlertDialog(
            onDismissRequest = { mentionPickerVisible = false },
            containerColor = Color.White,
            title = { Text(text = stringResource(R.string.composer_mention_title), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E2E2E)) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = mentionQuery,
                        onValueChange = { mentionQuery = it },
                        placeholder = { Text(stringResource(R.string.composer_mention_search)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (candidates.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_no_result),
                            fontSize = 13.sp,
                            color = Color(0xFF9D9D9D),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(candidates, key = { it.identifier }) { memo ->
                            val snippet = memo.content.replace(Regex("\\s+"), " ").trim().take(40)
                                .ifBlank { memo.identifier }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        insertMention(memo)
                                        mentionPickerVisible = false
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = memo.date.toString().take(10),
                                    fontSize = 12.sp,
                                    color = Color(0xFF9D9D9D)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = snippet,
                                    fontSize = 14.sp,
                                    color = Color(0xFF323232),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mentionPickerVisible = false }) {
                    Text(text = stringResource(R.string.cancel), color = Color(0xFF9D9D9D))
                }
            }
        )
    }
}

/** 写在 FlomoComposerSheet 里不方便闭包捕获太多东西，这里单独一块。 */
@Composable
private fun ComposerBottomBar(
    value: TextFieldValue,
    commit: (TextFieldValue) -> Unit,
    canSend: Boolean,
    formatBarVisible: Boolean,
    onToggleFormat: () -> Unit,
    onPickImages: () -> Unit,
    onPickVideos: () -> Unit,
    onPickFile: () -> Unit,
    onMic: () -> Unit,
    onSend: () -> Unit,
    onOpenFullEditor: () -> Unit,
) {
    var moreExpanded by remember { mutableStateOf(false) }
    val toolTint = Color(0xFF454545)

    // flomo 5.7.0 真机实测（toolbar_container）：
    // 高 48dp，左右 12dp 外边距；工具热区 36dp，标签键 27dp，两处分隔区各 18dp；
    // 右侧空输入时「麦克风白圆 36dp + 间隔 8dp + 灰底发送胶囊 52×36dp」，
    // 有文字时只剩「绿底 #67CC81 发送胶囊 52×36dp」，上面没有麦克风。
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 11.dp, end = 12.dp, bottom = 8.dp)
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // #（flomo 真机墨迹 16dp 斜体粗线，# 热区 27dp 但中心比文字版再靠左 4dp）
        ComposerTool(
            contentDescription = stringResource(R.string.tag),
            onClick = { commit(value.insertAtCursor("#")) },
            width = 27.dp
        ) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_composer_hash),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = toolTint
            )
        }
        Spacer(modifier = Modifier.width(4.dp))

        // 图片
        ComposerTool(
            contentDescription = stringResource(R.string.add_image),
            onClick = onPickImages
        ) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_composer_image),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = toolTint
            )
        }

        ToolbarDivider()

        // B（所见即所得加粗：底层仍写 **…**，输入框里直接渲染成粗体）
        ComposerTool(
            contentDescription = stringResource(R.string.composer_bold),
            onClick = { commit(value.toggleWrap("**", "**")) }
        ) {
            // flomo 真机 B 墨迹 46×56px（13×16dp），比原来的 19sp 再大一档
            Text(
                text = "B",
                fontSize = 23.sp,
                fontWeight = FontWeight.Black,
                color = toolTint
            )
        }

        // 无序列表
        ComposerTool(
            contentDescription = stringResource(R.string.composer_list),
            onClick = { commit(value.toggleLinePrefix("- ")) }
        ) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_composer_list),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = toolTint
            )
        }

        ToolbarDivider()

        // … ：待办 / 引用 / 分割线 / 视频 / 附件 / 完整编辑器
        Box {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (formatBarVisible) Color(0xFFEFEFEF) else Color.Transparent)
                    .combinedClickable(
                        onClick = onToggleFormat,
                        onLongClick = { moreExpanded = true }
                    ),
                contentAlignment = Alignment.Center
            ) {
                // flomo 真机「…」三枚 14px 圆点、间距 21px，整体约 16dp 宽
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_composer_more),
                    contentDescription = stringResource(R.string.composer_more_tools),
                    modifier = Modifier.size(22.dp),
                    tint = if (formatBarVisible) Color(0xFF1F1F1F) else toolTint
                )
            }
            DropdownMenu(
                expanded = moreExpanded,
                onDismissRequest = { moreExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.composer_todo)) },
                    leadingIcon = { Icon(Icons.Outlined.CheckBox, contentDescription = null) },
                    onClick = {
                        moreExpanded = false
                        commit(value.toggleLinePrefix("- [ ] "))
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.composer_quote)) },
                    leadingIcon = { Icon(Icons.Outlined.FormatQuote, contentDescription = null) },
                    onClick = {
                        moreExpanded = false
                        commit(value.toggleLinePrefix("> "))
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.composer_divider)) },
                    onClick = {
                        moreExpanded = false
                        commit(value.insertAtCursor("\n---\n"))
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.add_video)) },
                    onClick = {
                        moreExpanded = false
                        onPickVideos()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.attachment)) },
                    onClick = {
                        moreExpanded = false
                        onPickFile()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.composer_full_editor)) },
                    onClick = {
                        moreExpanded = false
                        onOpenFullEditor()
                    }
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // 麦克风只在空输入时出现（有文字时 flomo 隐藏它，只留发送）
        if (!canSend) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Color(0xFFF2F2F2), CircleShape)
                    .clickable(onClick = onMic),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_home_input_mic),
                    contentDescription = stringResource(R.string.voice_input),
                    modifier = Modifier.size(20.dp),
                    tint = ComposerSendGreen
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        // 发送：52×36dp 圆角胶囊，有内容 #67CC81，空输入 #EFEFEF
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (canSend) ComposerSendGreen else Color(0xFFEFEFEF))
                .clickable(enabled = canSend, onClick = onSend),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_composer_send),
                contentDescription = stringResource(R.string.confirm),
                // 真机里纸飞机墨迹 62×58px，中心比胶囊几何中心偏右约 5px（1.4dp）
                modifier = Modifier.size(22.dp).offset(x = 1.dp),
                tint = if (canSend) Color.White else Color(0xFFD4D4D4)
            )
        }
    }
}

private val ComposerGreen = Color(0xFF30CF79)

/** flomo 5.7.0 输入条发送按钮实测色 #67CC81（不是抽屉/主色那个 #30CF79）。 */
private val ComposerSendGreen = Color(0xFF67CC81)

/** 底部工具条上一枚图标按钮（flomo 热区 36dp，标签键 27dp）。 */
@Composable
private fun ComposerTool(
    contentDescription: String,
    onClick: () -> Unit,
    width: androidx.compose.ui.unit.Dp = 36.dp,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = width, height = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun FormatBarButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 48.dp, height = 40.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun FormatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(20.dp)
            .background(Color(0xFFE8E8E8))
    )
}

@Composable
private fun ToolbarDivider() {
    // 真机两处分隔区各 18dp 宽，中间一条 1dp 浅灰线
    Box(
        modifier = Modifier.size(width = 18.dp, height = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(22.dp)
                .background(Color(0xFFEDEDED))
        )
    }
}

/** 已加上的图片 / 视频 / 附件：56dp 缩略图，右上角一颗删除。 */
@Composable
private fun AttachmentStrip(
    attachments: List<ResourceEntity>,
    onRemove: (ResourceEntity) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(attachments, key = { it.identifier }) { resource ->
            Box(modifier = Modifier.size(56.dp)) {
                val isImage = resource.mimeType?.startsWith("image/") == true
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFF4F4F4)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isImage) {
                        AsyncImage(
                            model = resource.localUri ?: resource.uri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(56.dp)
                        )
                    } else {
                        Text(
                            text = resource.filename.take(4),
                            fontSize = 11.sp,
                            color = Color(0xFF9D9D9D),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC000000))
                        .clickable { onRemove(resource) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.flomo_ic_lucide_x),
                        contentDescription = stringResource(R.string.delete),
                        modifier = Modifier.size(10.dp),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

private fun TextFieldValue.insertAtCursor(insert: String): TextFieldValue {
    val start = selection.min.coerceIn(0, text.length)
    val end = selection.max.coerceIn(0, text.length)
    val newText = text.replaceRange(start, end, insert)
    return TextFieldValue(newText, TextRange(start + insert.length))
}

/** 用 [prefix] + 选中内容 + [suffix] 包住选区；没选中就留个空壳并把光标放中间。 */
private fun TextFieldValue.wrap(prefix: String, suffix: String): TextFieldValue {
    val start = selection.min.coerceIn(0, text.length)
    val end = selection.max.coerceIn(0, text.length)
    val selected = text.substring(start, end)
    val newText = text.replaceRange(start, end, prefix + selected + suffix)
    val cursor = if (selected.isEmpty()) start + prefix.length
    else start + prefix.length + selected.length + suffix.length
    return TextFieldValue(newText, TextRange(cursor))
}

/** 所见即所得开关：选区已被前后标记包住就取消，否则包上（B / U / 底色）。 */
private fun TextFieldValue.toggleWrap(prefix: String, suffix: String): TextFieldValue {
    var start = selection.min.coerceIn(0, text.length)
    var end = selection.max.coerceIn(0, text.length)
    if (start == end && text.isNotEmpty()) {
        // 没有选区时：像 flomo 那样把光标所在的词直接变粗/变下划线/加底色，
        // 而不是插一对空的 `****`（空标记在输入法下容易把光标顶到标记外面）。
        val wordChar = { c: Char -> !c.isWhitespace() && c != '#' && c != '*' && c != '+' && c != '=' && c != '[' && c != ']' }
        var ws = start
        while (ws > 0 && wordChar(text[ws - 1])) ws--
        var we = end
        while (we < text.length && wordChar(text[we])) we++
        if (we > ws) {
            start = ws
            end = we
        }
    }
    val selected = text.substring(start, end)
    // 选区自身带着标记 → 去掉
    if (selected.length >= prefix.length + suffix.length &&
        selected.startsWith(prefix) && selected.endsWith(suffix)
    ) {
        val inner = selected.substring(prefix.length, selected.length - suffix.length)
        val newText = text.replaceRange(start, end, inner)
        return TextFieldValue(newText, TextRange(start, start + inner.length))
    }
    // 选区外面已经有标记 → 去掉
    if (start >= prefix.length && end + suffix.length <= text.length &&
        text.regionMatches(start - prefix.length, prefix, 0, prefix.length) &&
        text.regionMatches(end, suffix, 0, suffix.length)
    ) {
        val newText = text.removeRange(end, end + suffix.length).removeRange(start - prefix.length, start)
        return TextFieldValue(newText, TextRange(start - prefix.length, end - prefix.length))
    }
    val newText = text.replaceRange(start, end, prefix + selected + suffix)
    val selection = if (selected.isEmpty()) {
        TextRange(start + prefix.length)
    } else {
        TextRange(start + prefix.length, start + prefix.length + selected.length)
    }
    return TextFieldValue(newText, selection)
}

/** 在当前行首加 / 去掉一个行前缀（列表、待办、引用）。 */
private fun TextFieldValue.toggleLinePrefix(prefix: String): TextFieldValue {
    val cursor = selection.min.coerceIn(0, text.length)
    val lineStart = if (cursor == 0) 0 else text.lastIndexOf('\n', cursor - 1) + 1
    return if (text.startsWith(prefix, lineStart)) {
        val newText = text.removeRange(lineStart, lineStart + prefix.length)
        TextFieldValue(newText, TextRange((cursor - prefix.length).coerceAtLeast(lineStart)))
    } else {
        val newText = text.substring(0, lineStart) + prefix + text.substring(lineStart)
        TextFieldValue(newText, TextRange(cursor + prefix.length))
    }
}
