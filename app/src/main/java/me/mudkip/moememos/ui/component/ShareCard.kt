package me.mudkip.moememos.ui.component

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.mudkip.moememos.R
import me.mudkip.moememos.data.model.MemoRepresentable
import me.mudkip.moememos.ext.string
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SHARE_TAG_REGEX = Regex("#[\\p{L}\\p{N}_\\-/]+")
private val CARD_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm", Locale.getDefault())
private val MARKDOWN_IMAGE_REGEX = Regex("!\\[[^]]*]\\([^)]*\\)")
private val MARKDOWN_LINK_REGEX = Regex("\\[([^]]*)]\\([^)]*\\)")
private val MARKDOWN_INLINE_REGEX = Regex("[*_~`]{1,3}")

/**
 * Renders a memo into a flomo-flavoured share card and shares it as a PNG.
 *
 * The bitmap is drawn with a plain android Canvas rather than captured from the
 * Compose tree: layer capture inside a scrollable dialog proved unreliable (it could
 * come back blank), and native drawing also gives exact control over the typography
 * and the warm paper background.
 */
@Composable
fun MemoShareCardDialog(
    memo: MemoRepresentable,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hideTags by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var card by remember { mutableStateOf<Bitmap?>(null) }
    var rendering by remember { mutableStateOf(true) }

    val cardText = remember(memo.content, hideTags) {
        buildCardContent(memo.content, hideTags)
    }

    LaunchedEffect(cardText, memo.date) {
        rendering = true
        card = withContext(Dispatchers.Default) {
            runCatching { ShareCardRenderer.render(memo.date, cardText) }.getOrNull()
        }
        rendering = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(R.string.share_card.string) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    val bitmap = card
                    when {
                        bitmap != null -> Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = R.string.share_card.string,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth()
                        )

                        rendering -> CircularProgressIndicator(
                            modifier = Modifier
                                .padding(48.dp)
                                .height(28.dp)
                        )

                        else -> Text(
                            text = R.string.share_card_failed.string,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = R.string.share_card_hide_tags.string, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = hideTags, onCheckedChange = { hideTags = it })
                }
                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !working && card != null,
                onClick = {
                    val bitmap = card ?: return@TextButton
                    if (working) return@TextButton
                    working = true
                    error = null
                    scope.launch {
                        val shared = withContext(Dispatchers.IO) { shareBitmap(context, bitmap) }
                        working = false
                        if (shared) onDismiss() else error = R.string.share_card_failed.string
                    }
                }
            ) {
                Text(R.string.share_card_share.string)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(R.string.close.string) }
        }
    )
}

/**
 * Prepares card text: optionally strips `#tags`, removes markdown noise that would
 * look like garbage on an image, and clamps very long memos.
 */
private fun buildCardContent(raw: String, hideTags: Boolean): String {
    var text = raw
    text = text.replace(MARKDOWN_IMAGE_REGEX, "")
    text = text.replace(MARKDOWN_LINK_REGEX, "$1")
    if (hideTags) {
        text = text.replace(SHARE_TAG_REGEX, "")
    }
    text = text.replace(MARKDOWN_INLINE_REGEX, "")
    text = text.lineSequence()
        .joinToString("\n") { line ->
            val trimmed = line.trimStart()
            when {
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> "· " + trimmed.drop(2)
                trimmed.startsWith("&gt; ") || trimmed.startsWith("> ") -> trimmed.drop(2)
                trimmed.matches(Regex("^#{1,6}\\s+.*")) -> trimmed.replaceFirst(Regex("^#{1,6}\\s+"), "")
                else -> line
            }
        }
    text = text.replace(Regex("\n{3,}"), "\n\n").trim()
    if (text.isEmpty()) return " "
    if (text.length <= CARD_MAX_CHARS) return text
    val cut = text.take(CARD_MAX_CHARS)
    val lastBreak = cut.lastIndexOf('\n')
    return (if (lastBreak > CARD_MAX_CHARS / 2) cut.take(lastBreak) else cut).trimEnd() + "…"
}

private const val CARD_MAX_CHARS = 700

/**
 * Draws the share card at a fixed 1080px width. Everything is plain android.graphics,
 * so the result does not depend on the current theme or on Compose measure/draw timing.
 */
private object ShareCardRenderer {
    private const val WIDTH = 1080
    private const val PAD_H = 96f
    private const val PAD_TOP = 104f
    private const val PAD_BOTTOM = 88f
    private const val DATE_SIZE = 30f
    private const val BODY_SIZE = 50f
    private const val FOOT_SIZE = 26f
    private const val GAP_DATE_BODY = 34f
    private const val GAP_BODY_FOOT = 64f

    private const val BG = 0xFFFCF9F4.toInt()
    private const val INK = 0xFF2F2B26.toInt()
    private const val MUTED = 0xFFB5A999.toInt()
    private const val ACCENT = 0xFFE8590C.toInt()
    private const val RULE = 0xFFEDE3D6.toInt()

    fun render(date: Instant, body: String): Bitmap {
        val textWidth = (WIDTH - PAD_H * 2).toInt()

        val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED
            textSize = DATE_SIZE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            letterSpacing = 0.08f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            textSize = BODY_SIZE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val footPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED
            textSize = FOOT_SIZE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            letterSpacing = 0.12f
        }

        val bodyLayout = StaticLayout.Builder
            .obtain(body, 0, body.length, bodyPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.72f)
            .setIncludePad(false)
            .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .build()

        val dateLine = DATE_SIZE * 1.3f
        val footLine = FOOT_SIZE * 1.4f
        val height = (
            PAD_TOP + dateLine + GAP_DATE_BODY + bodyLayout.height +
                GAP_BODY_FOOT + 1f + 40f + footLine + PAD_BOTTOM
            ).toInt().coerceAtLeast(WIDTH / 2)

        val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(BG)

        // Accent dot + date line.
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ACCENT }
        val dotRadius = 7f
        val dateBaseline = PAD_TOP + DATE_SIZE
        canvas.drawCircle(PAD_H + dotRadius, dateBaseline - DATE_SIZE * 0.34f, dotRadius, dotPaint)
        canvas.drawText(
            CARD_DATE_FORMATTER.format(date.atZone(ZoneId.systemDefault())),
            PAD_H + dotRadius * 2 + 20f,
            dateBaseline,
            datePaint
        )

        canvas.save()
        canvas.translate(PAD_H, PAD_TOP + dateLine + GAP_DATE_BODY)
        bodyLayout.draw(canvas)
        canvas.restore()

        val ruleTop = PAD_TOP + dateLine + GAP_DATE_BODY + bodyLayout.height + GAP_BODY_FOOT
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RULE
            strokeWidth = 2f
        }
        canvas.drawLine(PAD_H, ruleTop, WIDTH - PAD_H, ruleTop, rulePaint)

        val footBaseline = ruleTop + 40f + FOOT_SIZE
        canvas.drawText("MoeMemos", PAD_H, footBaseline, footPaint)
        footPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("记下此刻", WIDTH - PAD_H, footBaseline, footPaint)

        return bitmap
    }
}

private fun shareBitmap(context: Context, bitmap: Bitmap): Boolean {
    return runCatching {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "memo-${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, null))
        true
    }.getOrDefault(false)
}
