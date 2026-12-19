package me.mudkip.moememos.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration

/**
 * 发笔记输入框的「所写即所得」：
 * - `#tag` 着色（与卡片里 Markdown 标签一致：蓝字 #5783F7 + 淡底 #EFF3FD）
 * - `**粗体**` 隐藏星号并加粗
 * - `++下划线++` 隐藏加号并画下划线
 * - `==高亮==` 隐藏等号并铺 flomo 同款底色 #FFFFB4
 * - `[[关联笔记]]` 隐藏双方括号，显示成 `@摘要` 的蓝色下划线提及
 * 存储的正文仍然是 Markdown 风格的纯文本，卡片渲染在 Markdown.kt 的 annotator 里做对应处理。
 */
class ComposerRichTextTransformation(
    private val mentionLabels: Map<String, String> = emptyMap(),
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val builder = buildAnnotatedString { append(text) }
        val out = AnnotatedString.Builder()
        val map = IntArray(raw.length + 1)
        var i = 0
        map[0] = 0
        var transformedLength = 0

        fun emitPlain(ch: Char) {
            out.append(ch)
            transformedLength++
        }

        while (i < raw.length) {
            val startOut = out.length
            // **粗体**
            if (raw.startsWith("**", i)) {
                val close = raw.indexOf("**", i + 2)
                if (close >= i + 2) {
                    for (k in i until i + 2) map[k] = startOut
                    out.pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    for (k in i + 2 until close) {
                        map[k] = out.length
                        out.append(raw[k])
                    }
                    out.pop()
                    map[close] = out.length
                    map[close + 1] = out.length
                    i = close + 2
                    map[i] = out.length
                    continue
                }
            }
            // ++下划线++
            if (raw.startsWith("++", i)) {
                val close = raw.indexOf("++", i + 2)
                if (close >= i + 2) {
                    for (k in i until i + 2) map[k] = startOut
                    out.pushStyle(SpanStyle(textDecoration = TextDecoration.Underline))
                    for (k in i + 2 until close) {
                        map[k] = out.length
                        out.append(raw[k])
                    }
                    out.pop()
                    map[close] = out.length
                    map[close + 1] = out.length
                    i = close + 2
                    map[i] = out.length
                    continue
                }
            }
            // ==高亮==
            if (raw.startsWith("==", i)) {
                val close = raw.indexOf("==", i + 2)
                if (close >= i + 2) {
                    for (k in i until i + 2) map[k] = startOut
                    out.pushStyle(SpanStyle(background = Color(0xFFFFFFB4)))
                    for (k in i + 2 until close) {
                        map[k] = out.length
                        out.append(raw[k])
                    }
                    out.pop()
                    map[close] = out.length
                    map[close + 1] = out.length
                    i = close + 2
                    map[i] = out.length
                    continue
                }
            }
            // [[关联笔记]]
            if (raw.startsWith("[[", i)) {
                val close = raw.indexOf("]]", i + 2)
                if (close > i + 2) {
                    val target = raw.substring(i + 2, close)
                    val display = "@" + (mentionLabels[target] ?: target).let {
                        if (it.length > 14) it.take(13) + "…" else it
                    }
                    // 整段（含原字符）映射到同一个起点：光标在提及里会吸附在词首，不会被拆开
                    for (k in i until close + 2) map[k] = startOut
                    out.pushStyle(
                        SpanStyle(
                            color = Color(0xFF5783F7),
                            textDecoration = TextDecoration.Underline,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    out.append(display)
                    transformedLength += display.length
                    out.pop()
                    i = close + 2
                    map[i] = out.length
                    continue
                }
            }
            // #标签
            if (raw[i] == '#' && (i + 1 >= raw.length || !raw[i + 1].isWhitespace())) {
                var end = i + 1
                while (end < raw.length && !raw[end].isWhitespace() && raw[end] != '#' && raw[end] != '*' && raw[end] != '=' && raw[end] != '+' && raw[end] != '[') end++
                if (end > i + 1) {
                    out.pushStyle(
                        SpanStyle(
                            color = Color(0xFF5783F7),
                            background = Color(0xFFEFF3FD),
                            fontWeight = FontWeight.Medium
                        )
                    )
                    for (k in i until end) {
                        map[k] = out.length
                        out.append(raw[k])
                        transformedLength++
                    }
                    out.pop()
                    i = end
                    map[i] = out.length
                    continue
                }
            }
            map[i] = out.length
            emitPlain(raw[i])
            i++
        }
        map[raw.length] = out.length
        val outLen = out.length
        val inverse = IntArray(outLen + 1)
        var r = 0
        for (t in 0..outLen) {
            while (r < raw.length && map[r + 1] <= t) r++
            inverse[t] = r
        }
        val transformed = out.toAnnotatedString()
        return TransformedText(
            transformed,
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int): Int =
                    map[offset.coerceIn(0, raw.length)].coerceIn(0, outLen)

                override fun transformedToOriginal(offset: Int): Int =
                    inverse[offset.coerceIn(0, outLen)].coerceIn(0, raw.length)
            }
        )
    }
}
