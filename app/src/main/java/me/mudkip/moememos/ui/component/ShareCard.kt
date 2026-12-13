package me.mudkip.moememos.ui.component

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.model.MemoRepresentable
import me.mudkip.moememos.ext.string
import java.io.File
import java.io.FileOutputStream
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SHARE_TAG_REGEX = Regex("#[\\p{L}\\p{N}_\\-/]+")
private val CARD_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm", Locale.getDefault())

/**
 * A single memo rendered as a shareable card: paper-like surface, an accent coloured
 * date line, the markdown body, and a small watermark.
 */
@Composable
fun MemoShareCard(
    memo: MemoRepresentable,
    content: String,
    modifier: Modifier = Modifier
) {
    val dateText = remember(memo.date) {
        CARD_DATE_FORMATTER.format(memo.date.atZone(ZoneId.systemDefault()))
    }
    Column(
        modifier = modifier
            .widthIn(max = 360.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 22.dp, vertical = 20.dp)
    ) {
        Text(
            text = dateText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(10.dp))
        Markdown(
            text = content.ifBlank { memo.content },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(18.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = R.string.share_card_watermark.string,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
            Text(
                text = "memos",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

/**
 * Preview dialog that renders the card off the composition tree and shares it as a PNG.
 */
@Composable
fun MemoShareCardDialog(
    memo: MemoRepresentable,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()
    var hideTags by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }

    val cardContent = remember(memo.content, hideTags) {
        buildCardContent(memo.content, hideTags)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(R.string.share_card.string) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawWithContent {
                            graphicsLayer.record(
                                density = this,
                                layoutDirection = layoutDirection,
                                size = IntSize(size.width.toInt(), size.height.toInt())
                            ) {
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(graphicsLayer)
                        }
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .padding(12.dp)
                ) {
                    MemoShareCard(
                        memo = memo,
                        content = cardContent,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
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
                enabled = !working,
                onClick = {
                    if (working) return@TextButton
                    working = true
                    error = null
                    scope.launch {
                        val bitmap = runCatching {
                            graphicsLayer.toImageBitmap().asAndroidBitmap()
                        }.getOrNull()
                        val shared = bitmap != null && shareBitmap(context, bitmap)
                        working = false
                        if (shared) {
                            onDismiss()
                        } else {
                            error = R.string.share_card_failed.string
                        }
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
 * Prepares card text: optionally strips `#tags`, collapses blank lines, and clamps
 * very long memos so the rendered card stays a reasonable size.
 */
private fun buildCardContent(raw: String, hideTags: Boolean): String {
    var text = raw
    if (hideTags) {
        text = text.replace(SHARE_TAG_REGEX, "")
    }
    text = text.replace(Regex("\n{3,}"), "\n\n").trim()
    if (text.length <= CARD_MAX_CHARS) return text
    val cut = text.take(CARD_MAX_CHARS)
    val lastBreak = cut.lastIndexOf('\n')
    return (if (lastBreak > CARD_MAX_CHARS / 2) cut.take(lastBreak) else cut).trimEnd() + "…"
}

private const val CARD_MAX_CHARS = 700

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
