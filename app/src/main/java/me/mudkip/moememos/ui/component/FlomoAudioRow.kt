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
    var preparing by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }

    // 性能：以前每渲染一条语音就 new 一个 MediaPlayer + prepareAsync（列表一屏十几条语音时
    // 主线程和 MediaServer 都被拖住，首页滚动发卡）。现在点了播放才创建，离屏/切走就释放。
    DisposableEffect(source) {
        if (source == null) {
            failed = true
        }
        onDispose {
            player?.let { mp -> runCatching { mp.stop(); mp.release() } }
            player = null
            playing = false
            preparing = false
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
        if (failed) return
        val mp = player
        if (mp != null) {
            runCatching {
                if (playing) {
                    mp.pause()
                    playing = false
                } else {
                    if (durationMs > 0 && positionMs >= durationMs) mp.seekTo(0)
                    mp.start()
                    playing = true
                }
            }.onFailure {
                failed = true
                playing = false
            }
            return
        }
        if (preparing || source == null) return
        preparing = true
        val created = MediaPlayer()
        runCatching {
            when (source) {
                is File -> created.setDataSource(source.absolutePath)
                is android.net.Uri -> created.setDataSource(context, source)
                else -> created.setDataSource(source.toString())
            }
            created.setOnPreparedListener { prepared ->
                preparing = false
                durationMs = prepared.duration.coerceAtLeast(0)
                player = prepared
                runCatching {
                    prepared.start()
                    playing = true
                }.onFailure {
                    failed = true
                    playing = false
                }
            }
            created.setOnCompletionListener {
                playing = false
                positionMs = 0
                it.seekTo(0)
            }
            created.setOnErrorListener { _, _, _ ->
                failed = true
                playing = false
                preparing = false
                true
            }
            created.prepareAsync()
        }.onFailure {
            failed = true
            preparing = false
            runCatching { created.release() }
        }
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

    // flomo 5.7.0 真机实测（newAudioView）：面板 1152×175px = 50dp 高、#F8F8F8、
    // 8dp 圆角；播放键是 42dp 宽热区里一枚纯黑圆角三角（无白底圆）；
    // 进度轨道 2dp #D5D5D5、滑块 8dp #B8B8B8 压在起点；时长与「原文 ›」12sp #9D9D9D。
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .height(50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFF8F8F8)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 42.dp, height = 50.dp)
                .pointerInput(failed) { if (!failed) detectTapGestures { toggle() } },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(
                    if (playing) R.drawable.flomo_ic_audio_pause else R.drawable.flomo_ic_audio_play
                ),
                contentDescription = stringResource(
                    if (playing) R.string.audio_pause else R.string.audio_play
                ),
                modifier = Modifier.size(20.dp),
                tint = Color.Black
            )
        }

        // 细进度线 + 圆形滑块：轨道 2dp，滑块 8dp 贴齐轨道左端
        Box(
            modifier = Modifier
                .weight(1f)
                .height(50.dp)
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
            val handleSize = 8.dp
            val handlePx = with(androidx.compose.ui.platform.LocalDensity.current) { handleSize.toPx() }
            val fraction = if (durationMs > 0) {
                (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
            } else {
                0f
            }
            Box(
                modifier = Modifier.fillMaxWidth().onSizeChanged { trackWidth = it.width },
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(Color(0xFFD5D5D5))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(Color(0xFF9D9D9D))
                )
                Box(
                    modifier = Modifier
                        .offset {
                            val max = (trackWidth - handlePx).coerceAtLeast(0f)
                            IntOffset((max * fraction).roundToInt(), 0)
                        }
                        .size(handleSize)
                        .clip(CircleShape)
                        .background(Color(0xFFB8B8B8))
                        .align(Alignment.CenterStart)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = formatDuration(if (durationMs > 0) durationMs else positionMs),
            fontSize = 12.sp,
            color = Color(0xFF9D9D9D)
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
                    color = Color(0xFF9D9D9D)
                )
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_arrow_right),
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = Color(0xFF9D9D9D)
                )
            }
            Spacer(modifier = Modifier.width(13.dp))
        }
    }
}

private fun formatDuration(ms: Int): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
