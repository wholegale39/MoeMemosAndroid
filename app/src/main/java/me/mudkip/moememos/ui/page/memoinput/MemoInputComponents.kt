package me.mudkip.moememos.ui.page.memoinput

import android.content.ClipData
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Attachment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import me.mudkip.moememos.R
import me.mudkip.moememos.data.local.entity.ResourceEntity
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.data.model.MemoVisibility
import me.mudkip.moememos.ext.icon
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ext.titleResource
import me.mudkip.moememos.ui.component.Attachment
import me.mudkip.moememos.ui.component.InputImage
import me.mudkip.moememos.ui.component.InputVideo
import me.mudkip.moememos.viewmodel.MemoInputViewModel

@Composable
internal fun MemoInputTopBar(
    isEditMode: Boolean,
    canSubmit: Boolean,
    onClose: () -> Unit,
    onSubmit: () -> Unit
) {
    // flomo 的编辑器顶部是一条安静的行：左边一个 ✕，右边一个文字提交。
    // 没有标题、没有底色差、没有 elevation——编辑这件事本身不需要「应用栏」。
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .height(48.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // flomo 的编辑器关闭键是 `ic_lucide_x`（16dp 图形 / 36×48 点击区）
        Box(
            modifier = Modifier
                .size(36.dp, 48.dp)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_lucide_x),
                contentDescription = stringResource(R.string.close),
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        TextButton(onClick = onSubmit, enabled = canSubmit) {
            Text(
                text = stringResource(R.string.post),
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun FormattingButtons(
    onFormat: (MarkdownFormat) -> Unit,
) {
    MarkdownFormat.entries.forEach { format ->
        IconButton(onClick = { onFormat(format) }) {
            when (format) {
                MarkdownFormat.BOLD -> Icon(Icons.Outlined.FormatBold, contentDescription = format.label)
                MarkdownFormat.ITALIC -> Icon(Icons.Outlined.FormatItalic, contentDescription = format.label)
                MarkdownFormat.STRIKETHROUGH -> Icon(Icons.Outlined.FormatStrikethrough, contentDescription = format.label)
                MarkdownFormat.BULLET -> Icon(Icons.AutoMirrored.Outlined.FormatListBulleted, contentDescription = format.label)
                MarkdownFormat.NUMBERED -> Icon(Icons.Outlined.FormatListNumbered, contentDescription = format.label)
                MarkdownFormat.H1, MarkdownFormat.H2, MarkdownFormat.H3 -> Text(
                    text = format.label,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
    }
}

@Composable
internal fun MemoInputBottomBar(
    currentAccount: Account?,
    currentVisibility: MemoVisibility,
    visibilityMenuExpanded: Boolean,
    onVisibilityExpandedChange: (Boolean) -> Unit,
    onVisibilitySelected: (MemoVisibility) -> Unit,
    tags: List<String>,
    tagMenuExpanded: Boolean,
    onTagExpandedChange: (Boolean) -> Unit,
    onHashTagClick: () -> Unit,
    onTagSelected: (String) -> Unit,
    onToggleTodoItem: () -> Unit,
    onPickImage: () -> Unit,
    onPickVideo: () -> Unit = {},
    onPickAttachment: () -> Unit,
    onTakePhoto: () -> Unit,
    onFormat: (MarkdownFormat) -> Unit,
    isListening: Boolean = false,
    onToggleVoiceInput: () -> Unit = {},
    onAiAssist: (AiAssistAction) -> Unit = {},
    aiAssistEnabled: Boolean = false,
) {
    val scrollState = rememberScrollState()

    // 不用 BottomAppBar：它固定 80dp 高并铺一层 surface 底色，在通栏编辑区下面
    // 会切出一条「工具栏」。flomo 这里就是一排 48dp 图标，和页面同色。
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .padding(horizontal = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.horizontalScroll(scrollState),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentAccount !is Account.Local) {
                    Box {
                        DropdownMenu(
                            expanded = visibilityMenuExpanded,
                            onDismissRequest = { onVisibilityExpandedChange(false) },
                            properties = PopupProperties(focusable = false)
                        ) {
                            enumValues<MemoVisibility>().forEach { visibility ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(visibility.titleResource)) },
                                    onClick = {
                                        onVisibilitySelected(visibility)
                                        onVisibilityExpandedChange(false)
                                    },
                                    leadingIcon = {
                                        Icon(
                                            visibility.icon,
                                            contentDescription = stringResource(visibility.titleResource)
                                        )
                                    },
                                    trailingIcon = {
                                        if (currentVisibility == visibility) {
                                            Icon(Icons.Outlined.Check, contentDescription = null)
                                        }
                                    }
                                )
                            }
                        }
                        IconButton(onClick = { onVisibilityExpandedChange(!visibilityMenuExpanded) }) {
                            Icon(
                                currentVisibility.icon,
                                contentDescription = stringResource(currentVisibility.titleResource)
                            )
                        }
                    }
                }

                if (tags.isEmpty()) {
                    IconButton(onClick = onHashTagClick) {
                        Icon(Icons.Outlined.Tag, contentDescription = stringResource(R.string.tag))
                    }
                } else {
                    Box {
                        DropdownMenu(
                            expanded = tagMenuExpanded,
                            onDismissRequest = { onTagExpandedChange(false) },
                            properties = PopupProperties(focusable = false)
                        ) {
                            tags.forEach { tag ->
                                DropdownMenuItem(
                                    text = { Text(tag) },
                                    onClick = {
                                        onTagSelected(tag)
                                        onTagExpandedChange(false)
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Tag, contentDescription = null)
                                    }
                                )
                            }
                        }
                        IconButton(onClick = { onTagExpandedChange(!tagMenuExpanded) }) {
                            Icon(Icons.Outlined.Tag, contentDescription = stringResource(R.string.tag))
                        }
                    }
                }

                IconButton(onClick = onToggleTodoItem) {
                    Icon(Icons.Outlined.CheckBox, contentDescription = stringResource(R.string.add_task))
                }

                IconButton(onClick = onPickImage) {
                    Icon(Icons.Outlined.Image, contentDescription = stringResource(R.string.add_image))
                }

                IconButton(onClick = onPickVideo) {
                    Icon(Icons.Outlined.VideoLibrary, contentDescription = stringResource(R.string.add_video))
                }

                IconButton(onClick = onPickAttachment) {
                    Icon(Icons.Outlined.Attachment, contentDescription = stringResource(R.string.attachment))
                }

                IconButton(onClick = onTakePhoto) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = stringResource(R.string.take_photo))
                }

                // Voice input toggle
                IconButton(onClick = onToggleVoiceInput) {
                    if (isListening) {
                        Icon(
                            Icons.Filled.Stop,
                            contentDescription = stringResource(R.string.voice_input),
                            tint = MaterialTheme.colorScheme.error
                        )
                    } else {
                        // 与首页输入条同一枚麦克风（`drawable/ic_home_input_mic`）
                        Icon(
                            painter = painterResource(R.drawable.flomo_ic_home_input_mic),
                            contentDescription = stringResource(R.string.voice_input),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // AI assist dropdown
                if (aiAssistEnabled) {
                    var aiMenuExpanded by remember { mutableStateOf(false) }
                    Box {
                        DropdownMenu(
                            expanded = aiMenuExpanded,
                            onDismissRequest = { aiMenuExpanded = false },
                        ) {
                            AiAssistAction.entries.forEach { action ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(action.titleRes)) },
                                    onClick = {
                                        aiMenuExpanded = false
                                        onAiAssist(action)
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                                    }
                                )
                            }
                        }
                        IconButton(onClick = { aiMenuExpanded = !aiMenuExpanded }) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = stringResource(R.string.ai_assist))
                        }
                    }
                }

                Spacer(modifier = Modifier.size(4.dp))

                FormattingButtons(onFormat = onFormat)
            }
        }
    }
}

enum class AiAssistAction(val titleRes: Int) {
    POLISH(R.string.ai_assist_polish),
    SUMMARIZE(R.string.ai_assist_summarize),
    EXPAND(R.string.ai_assist_expand),
    TRANSLATE(R.string.ai_assist_translate),
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MemoInputEditor(
    modifier: Modifier = Modifier,
    text: TextFieldValue,
    onTextChange: (TextFieldValue) -> Unit,
    focusRequester: FocusRequester,
    validMimeTypePrefixes: Set<String>,
    onDroppedText: (String) -> Unit,
    uploadResources: List<ResourceEntity>,
    inputViewModel: MemoInputViewModel
) {
    val imageResources = remember(uploadResources) {
        uploadResources.filter { it.mimeType?.startsWith("image/", ignoreCase = true) == true }
    }
    val videoResources = remember(uploadResources) {
        uploadResources.filter { it.mimeType?.startsWith("video/", ignoreCase = true) == true }
    }
    val attachmentResources = remember(uploadResources) {
        uploadResources.filterNot {
            it.mimeType?.startsWith("image/", ignoreCase = true) == true ||
                it.mimeType?.startsWith("video/", ignoreCase = true) == true
        }
    }

    Column(
        modifier
            .fillMaxHeight()
            .dragAndDropTarget(
                shouldStartDragAndDrop = accept@{ startEvent ->
                    startEvent
                        .mimeTypes()
                        .any { eventMimeType ->
                            validMimeTypePrefixes.any(eventMimeType::startsWith)
                        }
                },
                target = object : DragAndDropTarget {
                    override fun onDrop(event: DragAndDropEvent): Boolean {
                        val androidDragEvent = event.toAndroidDragEvent()
                        val concatText = androidDragEvent.clipData
                            .textList()
                            .fold("") { acc, droppedText ->
                                if (acc.isNotBlank()) {
                                    acc.trimEnd { it == '\n' } + "\n\n" + droppedText.trimStart { it == '\n' }
                                } else {
                                    droppedText
                                }
                            }
                        onDroppedText(concatText)
                        return true
                    }
                }
            )
    ) {
    // flomo 的编辑区是通栏的：没有框、没有圆角、没有容器底色和输入框内边距，
    // 文字直接从左边距开始，铺满整屏。之前用 TextField（哪怕去掉了 indicator）
    // 仍带着 M3 的 16dp 内边距和 56dp 最小高度，看起来像一张「表单卡片」。
    // BasicTextField 才是无装饰的原始文本画布。
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .weight(1f)
    ) {
        if (text.text.isEmpty()) {
            Text(
                text = R.string.any_thoughts.string,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        BasicTextField(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester),
            value = text,
            onValueChange = onTextChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
        )
    }

        if (imageResources.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .height(80.dp)
                    .padding(
                        start = 15.dp,
                        end = 15.dp,
                        bottom = if (attachmentResources.isEmpty()) 15.dp else 8.dp
                    ),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(imageResources, key = { it.identifier }) { resource ->
                    InputImage(resource = resource, inputViewModel = inputViewModel)
                }
            }
        }

        if (videoResources.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .height(80.dp)
                    .padding(
                        start = 15.dp,
                        end = 15.dp,
                        bottom = if (attachmentResources.isEmpty()) 15.dp else 8.dp
                    ),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(videoResources, key = { it.identifier }) { resource ->
                    InputVideo(resource = resource, inputViewModel = inputViewModel)
                }
            }
        }

        if (attachmentResources.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .padding(start = 15.dp, end = 15.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(attachmentResources, key = { it.identifier }) { resource ->
                    Attachment(
                        resource = resource,
                        onRemove = { inputViewModel.deleteResource(resource.identifier) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun SaveChangesDialog(
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Changes?") },
        text = { Text("Do you want to save changes before exiting?") },
        confirmButton = {
            Button(onClick = onSave) {
                Text("Save")
            }
        },
        dismissButton = {
            Button(onClick = onDiscard) {
                Text("Discard")
            }
        }
    )
}

private fun ClipData.textList(): List<String> {
    return (0 until itemCount)
        .mapNotNull(::getItemAt)
        .mapNotNull { it.text?.toString() }
}
