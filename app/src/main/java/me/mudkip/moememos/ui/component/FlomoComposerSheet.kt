package me.mudkip.moememos.ui.component

import androidx.compose.foundation.background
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import me.mudkip.moememos.R
import me.mudkip.moememos.ext.string

/**
 * 发笔记弹层。
 *
 * flomo 的输入不是整屏编辑页，而是压在浏览列表上的一个底部弹层（背景模糊）：
 * 一条拖拽把手 → 一大片空白输入区 → 一行工具条（# / 图片 / 加粗 / 列表 / …）
 * → 右侧麦克风 + 发送。
 *
 * 本站原来的编辑页是整屏 Scaffold（顶栏关闭/保存 + 底部一整排工具），
 * 上报图片、视频、可见性这些重操作仍然留在那边；这个弹层只负责「随手记一句」，
 * 右下角的「…」把人送去整屏编辑页继续处理富内容。
 */
@Composable
fun FlomoComposerSheet(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onSend: () -> Unit,
    onMore: () -> Unit,
    onMic: () -> Unit,
    canSend: Boolean,
    modifier: Modifier = Modifier,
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

        // 输入区
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp)
                .padding(start = 20.dp, end = 20.dp, top = 12.dp)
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
                    .heightIn(min = 108.dp)
                    .focusRequester(focusRequester)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // 工具条 + 麦克风/发送
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ComposerTool(R.drawable.flomo_ic_symbol_tag, R.string.tag.string) {
                onValueChange(value.let { insertAtCursor(it, "#") })
            }
            ComposerTool(R.drawable.flomo_ic_composer_image, R.string.search_type_image.string) {
                onMore()
            }
            ToolDivider()
            ComposerTool(bold = true, label = R.string.composer_bold.string) {
                onValueChange(value.let { wrapSelection(it, "**", "**") })
            }
            ComposerTool(R.drawable.flomo_ic_composer_list, R.string.composer_bold.string) {
                onValueChange(value.let { insertAtLineStart(it, "- ") })
            }
            ToolDivider()
            ComposerTool(R.drawable.flomo_ic_lucide_ellipsis, R.string.composer_more_tools.string) {
                onMore()
            }

            Spacer(modifier = Modifier.weight(1f))

            // 麦克风：无底色的描边圆（flomo 这里不是绿实心）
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

    LaunchedEffect(Unit) {
        delay(200)
        focusRequester.requestFocus()
    }
}

@Composable
private fun ToolDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(14.dp)
            .background(Color(0xFFE8E8E8))
    )
}

@Composable
private fun ComposerTool(
    iconRes: Int? = null,
    label: String,
    bold: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (bold) {
            Text(text = "B", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        } else if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun insertAtCursor(value: TextFieldValue, insert: String): TextFieldValue {
    val start = value.selection.start.coerceIn(0, value.text.length)
    val end = value.selection.end.coerceIn(0, value.text.length)
    val newText = value.text.replaceRange(start, end, insert)
    return TextFieldValue(newText, TextRange(start + insert.length))
}

private fun wrapSelection(value: TextFieldValue, open: String, close: String): TextFieldValue {
    val start = value.selection.min.coerceIn(0, value.text.length)
    val end = value.selection.max.coerceIn(0, value.text.length)
    val selected = value.text.substring(start, end)
    val newText = value.text.replaceRange(start, end, open + selected + close)
    val cursor = if (selected.isEmpty()) start + open.length else start + open.length + selected.length + close.length
    return TextFieldValue(newText, TextRange(cursor))
}

private fun insertAtLineStart(value: TextFieldValue, prefix: String): TextFieldValue {
    val cursor = value.selection.start.coerceIn(0, value.text.length)
    val lineStart = value.text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let {
        if (it < 0) 0 else it + 1
    }
    val newText = value.text.substring(0, lineStart) + prefix + value.text.substring(lineStart)
    return TextFieldValue(newText, TextRange(cursor + prefix.length))
}
