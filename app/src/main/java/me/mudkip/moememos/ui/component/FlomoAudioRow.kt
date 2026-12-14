package me.mudkip.moememos.ui.component

import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import kotlinx.coroutines.delay
import me.mudkip.moememos.R
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.data.model.ResourceRepresentable
import java.io.File
import kotlin.math.roundToInt

/**
 * flomo 卡片里的语音条。
 *
 * 原实现把语音当成「附件」渲染成一颗 `AssistChip`（回形针 + 文件名），点开是分享面板。
 * flomo 的做法是卡片内嵌一个播放器：▶ 播放键 + 一条细进度线 + 时长 + 「原文 >」。
 *
 * 这里用系统 MediaPlayer 做最小实现：本地文件直接播，远端 url 交给它自己流式拉。
 * 拿不到时长或解码失败时退化成「点一下用外部应用打开」，不会把卡片搞崩。
 */
@Composable
fun FlomoAudioRow(
    resource: ResourceRepresentable,
    modifier: Modifier = Modifier,
    onOpenOriginal: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val source = remember(resource.uri, resource.localUri) {
        val local = (resource.localUri ?: resource.uri).toUri()
        when {
            local.scheme == "file" -> local.path?.let(::File)?.takeIf { it.exists() }
            local.scheme == "content" -> local
            else -> resource.uri
        }
    }

    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }

    DisposableEffect(source) {
        if (source == null) {
            failed = true
            onDispose { }
        } else {
            val mp = MediaPlayer()
            runCatching {
                when (source) {
                    is File -> mp.setDataSource(source.absolutePath)
                    is android.net.Uri -> mp.setDataSource(context, source)
                    else -> mp.setDataSource(source.toString())
                }
                mp.setOnPreparedListener {
                    durationMs = it.duration.coerceAtLeast(0)
                }
                mp.setOnCompletionListener {
                    playing = false
                    positionMs = 0
                    it.seekTo(0)
                }
                mp.setOnErrorListener { _, _, _ ->
                    failed = true
                    playing = false
                    true
                }
                mp.prepareAsync()
            }.onFailure { failed = true }
            player = mp
            onDispose {
                runCatching { mp.release() }
                player = null
            }
        }
    }

    LaunchedEffect(playing) {
        while (playing) {
            val mp = player
            if (mp != null) {
                positionMs = runCatching { mp.currentPosition }.getOrDefault(positionMs)
                if (durationMs == 0) {
                    durationMs = runCatching { mp.duration }.getOrDefault(0)
                }
            }
            delay(200)
        }
    }

    fun toggle() {
        val mp = player ?: return
        if (failed) return
        runCatching {
            if (playing) {
                mp.pause()
                playing = false
            } else {
                if (positionMs >= durationMs && durationMs > 0) mp.seekTo(0)
                mp.start()
                playing = true
            }
        }.onFailure { failed = true }
    }

    fun seekToFraction(fraction: Float) {
        val mp = player ?: return
        if (durationMs <= 0) return
        val target = (durationMs * fraction).toInt().coerceIn(0, durationMs)
        runCatching {
            mp.seekTo(target)
            positionMs = target
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Color.White)
                .pointerInput(failed) { if (!failed) detectTapGestures { toggle() } },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(
                    if (playing) R.string.audio_pause else R.string.audio_play
                ),
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.width(10.dp))

        // 细进度线 + 小圆点：flomo 的播放器没有轨道高度，就是一条 2dp 的线
        Box(
            modifier = Modifier
                .weight(1f)
                .height(20.dp)
                .pointerInput(durationMs) {
                    val width = size.width.toFloat()
                    detectTapGestures { offset ->
                        if (durationMs > 0 && width > 0f) {
                            seekToFraction((offset.x / width).coerceIn(0f, 1f))
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            var trackWidth by remember { mutableIntStateOf(0) }
            val fraction = if (durationMs > 0) {
                (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
            } else {
                0f
            }
            Box(modifier = Modifier.fillMaxWidth().onSizeChanged { trackWidth = it.width }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant)
                )
                Box(
                    modifier = Modifier
                        .offset { IntOffset((trackWidth * fraction).roundToInt(), 0) }
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant)
                        .align(Alignment.CenterStart)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = formatDuration(if (durationMs > 0) durationMs else positionMs),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (onOpenOriginal != null) {
            Spacer(modifier = Modifier.width(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .pointerInput(Unit) { detectTapGestures { onOpenOriginal() } }
                    .padding(horizontal = 2.dp)
            ) {
                Text(
                    text = R.string.memo_original.string,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_arrow_right),
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatDuration(ms: Int): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
