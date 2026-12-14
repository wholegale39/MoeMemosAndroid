package me.mudkip.moememos.ui.component

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import me.mudkip.moememos.R
import me.mudkip.moememos.ext.string
import java.io.File
import kotlin.math.abs

/** 录到的一段音频。`mimeType` 直接给上传用，m4a 容器在 memos 服务端也能播。 */
data class RecordedVoice(
    val file: File,
    val durationMs: Int,
    val mimeType: String = "audio/mp4",
)

/**
 * 本机录音。
 *
 * flomo 的语音记录就是**用系统录音机录一段本地音频**再上传（资源里能看到
 * `MediaRecorder` 的音频面板、`录音上传中…`、`删除录音` 这套文案），
 * 而不是把麦克风交给 Google 的语音识别对话框。原来我们用
 * `RecognizerIntent.ACTION_RECOGNIZE_SPEECH`，在没装 Google 语音服务的机器上
 * 直接不可用，而且只能拿到转写文本、拿不到音频本身。
 *
 * 这里换成 MediaRecorder：AAC / m4a、单声道 44.1kHz、64kbps，
 * 文件落在 `cacheDir/voice/`，上传成功后由调用方负责创建笔记。
 */
class VoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var output: File? = null
    private var startedAt = 0L
    private var running = false

    val isRecording: Boolean get() = running

    fun start(): Boolean {
        if (running) return true
        val dir = File(context.cacheDir, "voice").apply { mkdirs() }
        val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
        return try {
            @Suppress("DEPRECATION")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioChannels(1)
            mr.setAudioSamplingRate(44_100)
            mr.setAudioEncodingBitRate(64_000)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            output = file
            startedAt = SystemClock.elapsedRealtime()
            running = true
            true
        } catch (e: Throwable) {
            runCatching { recorder?.release() }
            recorder = null
            file.delete()
            running = false
            false
        }
    }

    /** 收尾并返回录音；太短（<600ms）或文件为空时删掉返回 null。 */
    fun stop(): RecordedVoice? {
        val mr = recorder ?: return null
        recorder = null
        running = false
        val duration = (SystemClock.elapsedRealtime() - startedAt).toInt()
        val file = output
        output = null
        val ok = runCatching { mr.stop() }.isSuccess
        runCatching { mr.release() }
        if (!ok || file == null || !file.exists() || file.length() == 0L || duration < 600) {
            file?.delete()
            return null
        }
        return RecordedVoice(file, duration)
    }

    fun cancel() {
        val mr = recorder
        recorder = null
        running = false
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        output?.delete()
        output = null
    }
}

/**
 * 录音卡片。flomo 的语音入口是一张压在输入条上的小卡：
 * 红点 + 计时 + 波形，底部两颗按钮（删除 / 完成）。
 */
@Composable
fun VoiceRecordSheet(
    onDismiss: () -> Unit,
    onRecorded: (RecordedVoice) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val recorder = remember { VoiceRecorder(context) }
    var running by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }

    fun begin() {
        failed = false
        if (!recorder.start()) {
            failed = true
            return
        }
        running = true
        elapsedMs = 0
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) begin() else failed = true
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) begin() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    // 计时；到 10 分钟自动收尾，避免录出一个超大文件。
    LaunchedEffect(running) {
        while (running) {
            delay(100)
            elapsedMs += 100
            if (elapsedMs >= MAX_DURATION_MS) {
                running = false
                recorder.stop()?.let(onRecorded)
                return@LaunchedEffect
            }
        }
    }

    // 离开页面（返回键、下拉关闭）时一定要停掉录音并删掉半成品。
    DisposableEffect(Unit) {
        onDispose { recorder.cancel() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RecordingDot(active = running)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = formatClock(elapsedMs),
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = if (failed) R.string.voice_record_failed.string
                else R.string.voice_record_hint.string,
                fontSize = 12.sp,
                color = if (failed) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        WaveformBars(active = running, modifier = Modifier.fillMaxWidth())

        Spacer(modifier = Modifier.height(20.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            // 删除整段录音（flomo 的 ic_voice_delete，红色垃圾桶）
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF4F4F4))
                    .clickable {
                        recorder.cancel()
                        running = false
                        onDismiss()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_voice_delete),
                    contentDescription = stringResource(R.string.voice_record_cancel),
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            if (failed) {
                Text(
                    text = R.string.voice_record_retry.string,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            recorder.cancel()
                            begin()
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                )
            } else {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(enabled = running) {
                            running = false
                            val voice = recorder.stop()
                            if (voice == null) {
                                failed = true
                                begin()
                            } else {
                                onRecorded(voice)
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.flomo_ic_composer_send),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = R.string.voice_record_done.string,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                }
            }
        }
    }
}

/** 一颗会呼吸的红点，替代「正在录音」四个字。 */
@Composable
private fun RecordingDot(active: Boolean) {
    val transition = rememberInfiniteTransition(label = "rec-dot")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rec-dot-alpha"
    )
    Box(
        modifier = Modifier
            .size(10.dp)
            .alpha(if (active) alpha else 0.3f)
            .clip(CircleShape)
            .background(Color(0xFFE47571))
    )
}

/**
 * 波形。没有真实振幅就用一组按时间变化的固定比例做「跳动」，
 * 目的只是告诉用户「在录」，不假装是真实电平。
 */
@Composable
private fun WaveformBars(active: Boolean, modifier: Modifier = Modifier) {
    val bars = 28
    val transition = rememberInfiniteTransition(label = "rec-wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(animation = tween(durationMillis = 1400)),
        label = "rec-wave-phase"
    )

    Row(
        modifier = modifier.height(38.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until bars) {
            val wave = abs(kotlin.math.sin(phase + i * 0.45f))
            val height = if (active) (8 + wave * 24).dp else 4.dp
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(height)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f + wave * 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}

private fun formatClock(ms: Int): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(total / 60, total % 60)
}

private const val MAX_DURATION_MS = 10 * 60 * 1000
