package me.mudkip.moememos.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import me.mudkip.moememos.R
import me.mudkip.moememos.data.local.entity.ResourceEntity
import me.mudkip.moememos.ext.string

/**
 * 发笔记弹层（flomo 的 `activity_input` + `InputCardView`）。
 *
 * 结构对照实测：背景压一层 60% 白（`floating_composer_content_scrim = #99FFFFFF`）、
 * 卡片 18dp 圆角（`inputCardCornerRadius`）、0.5dp `#1A000000` 描边、
 * 一条拖拽把手 → 输入区 → 底部工具条。
 *
 * 工具条只放 flomo 真正有的四个入口 —— 标签、图片、视频、附件，
 * 右侧麦克风 + 发送。上一版抄进「加粗 / 列表 / 更多」，但 flomo 的资源里
 * 根本没有 bold / list 这类图标（整包 298 枚自定义图标里没有一枚是格式图标），
 * 它的输入层只做「纯文本 + 媒体 + 标签」。格式化的那套在老的整屏编辑页（Aztec 工具条）。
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
    onMic: () -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    val text = value.text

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
                .padding(top = 8.dp, bottom = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFFE0E0E0))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White)
                // bg_input_card_stroke：0.5dp #1A000000，白卡压在白色弹层上要靠它分界
                .border(0.5.dp, Color(0x1A000000), RoundedCornerShape(18.dp))
                .padding(bottom = 8.dp)
        ) {
            // 输入区
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp)
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp)
            ) {
                if (text.isEmpty()) {
                    Text(
                        text = stringResource(R.string.composer_placeholder),
                        fontSize = 16.sp,
                        color = Color(0xFFBDBDBD)
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = LocalTextStyle.current.copy(
                        fontSize = 16.sp,
                        lineHeight = 26.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp)
                        .focusRequester(focusRequester)
                )
            }

            if (attachments.isNotEmpty()) {
                AttachmentStrip(
                    attachments = attachments,
                    onRemove = onRemoveAttachment
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // 工具条 + 麦克风/发送
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ComposerTool(R.drawable.flomo_ic_symbol_tag, R.string.tag.string) {
                    onValueChange(value.let { insertAtCursor(it, "#") })
                }
                ComposerTool(R.drawable.flomo_ic_photos_24, R.string.add_image.string, onPickImages)
                ComposerTool(R.drawable.flomo_ic_videos_24, R.string.add_video.string, onPickVideos)
                ComposerTool(R.drawable.flomo_ic_symbol_file, R.string.attachment.string, onPickFile)

                Spacer(modifier = Modifier.weight(1f))

                // 麦克风：本机录音（flomo 的语音卡片，不是 Google 识别对话框）
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF4F4F4))
                        .clickable(onClick = onMic),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.flomo_ic_home_input_mic),
                        contentDescription = stringResource(R.string.voice_input),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) MaterialTheme.colorScheme.primary else Color(0xFFEDEDED)
                        )
                        .clickable(enabled = canSend, onClick = onSend),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.flomo_ic_composer_send),
                        contentDescription = stringResource(R.string.confirm),
                        modifier = Modifier.size(18.dp),
                        tint = if (canSend) Color.White else Color(0xFFBDBDBD)
                    )
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        delay(200)
        focusRequester.requestFocus()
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

@Composable
private fun ComposerTool(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            modifier = Modifier.size(20.dp),
            tint = Color(0xFF323232)
        )
    }
}

private fun insertAtCursor(value: TextFieldValue, insert: String): TextFieldValue {
    val start = value.selection.start.coerceIn(0, value.text.length)
    val end = value.selection.end.coerceIn(0, value.text.length)
    val newText = value.text.replaceRange(start, end, insert)
    return TextFieldValue(newText, TextRange(start + insert.length))
}
