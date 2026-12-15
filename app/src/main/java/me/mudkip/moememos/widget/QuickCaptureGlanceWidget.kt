package me.mudkip.moememos.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import me.mudkip.moememos.MainActivity
import me.mudkip.moememos.R

/**
 * 「添加小部件」页里的三个快速记录小组件，对应 flomo 截图里的三种样式：
 *
 * | style | 样式 | 预览 |
 * |---|---|---|
 * | 0 | What's on your mind? + 🌱 + MEMOS | 极简、安静 |
 * | 1 | memos 绿字 + 现在的想法是… + 波形 / 加号 | 主推款 |
 * | 2 | 「写点什么」胶囊 + 麦克风 / 对话圆钮 | 紧凑 |
 *
 * 点卡片主体进发笔记弹层；点麦克风直接起录音（`ACTION_NEW_VOICE`）。
 */
class QuickCaptureGlanceWidget(private val style: Int) : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            GlanceTheme {
                QuickCaptureBody(context, style)
            }
        }
    }
}

@Composable
private fun QuickCaptureBody(context: Context, style: Int) {
    val openInput = actionStartActivity(createNewMemoIntent(context))
    val openVoice = actionStartActivity(createNewVoiceIntent(context))
    when (style) {
        1 -> BrandStyle(openInput, openVoice)
        2 -> WriteStyle(openInput, openVoice)
        else -> MindStyle(openInput)
    }
}

private fun fixedColor(color: Color) = ColorProvider(day = color, night = color)

private val TextGray = fixedColor(Color(0xFF9D9D9D))
private val TextFaint = fixedColor(Color(0xFFBDBDBD))
private val TextDark = fixedColor(Color(0xFF323232))
private val FlomoGreen = fixedColor(Color(0xFF30CF79))
private val TextWhite = fixedColor(Color.White)

/** 公共外框：白底圆角卡 + 一点内边距。 */
@Composable
private fun MindStyle(openInput: androidx.glance.action.Action) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_quick_bg))
            .clickable(openInput)
            .padding(14.dp)
    ) {
        Text(
            text = "What's on your mind?",
            style = TextStyle(color = TextFaint, fontSize = 11.sp)
        )
        Spacer(modifier = GlanceModifier.height(3.dp))
        Text(
            text = "现在的想法是…",
            style = TextStyle(color = TextGray, fontSize = 15.sp)
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        Text(
            text = "🌱",
            style = TextStyle(fontSize = 20.sp)
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(
                modifier = GlanceModifier
                    .width(3.dp)
                    .height(13.dp)
                    .background(FlomoGreen)
            )
            Spacer(modifier = GlanceModifier.width(5.dp))
            Text(
                text = "MEMOS",
                style = TextStyle(color = TextGray, fontSize = 11.sp)
            )
        }
    }
}

@Composable
private fun BrandStyle(openInput: androidx.glance.action.Action, openVoice: androidx.glance.action.Action) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_quick_bg))
            .clickable(openInput)
            .padding(14.dp)
    ) {
        Text(
            text = "memos",
            style = TextStyle(color = FlomoGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = GlanceModifier.height(3.dp))
        Text(
            text = "现在的想法是…",
            style = TextStyle(color = TextDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .width(54.dp)
                    .height(26.dp)
                    .background(ImageProvider(R.drawable.widget_quick_pill))
                    .clickable(openVoice),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.flomo_ic_home_input_mic),
                    contentDescription = "语音",
                    modifier = GlanceModifier.size(15.dp),
                    colorFilter = ColorFilter.tint(FlomoGreen)
                )
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            Box(
                modifier = GlanceModifier
                    .size(40.dp)
                    .background(ImageProvider(R.drawable.widget_quick_plus))
                    .clickable(openInput),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+",
                    style = TextStyle(color = TextWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun WriteStyle(openInput: androidx.glance.action.Action, openVoice: androidx.glance.action.Action) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_quick_bg))
            .clickable(openInput)
            .padding(14.dp)
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(34.dp)
                .background(ImageProvider(R.drawable.widget_quick_pill))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.flomo_ic_hub_pinwheel),
                contentDescription = null,
                modifier = GlanceModifier.size(14.dp),
                colorFilter = ColorFilter.tint(FlomoGreen)
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = "写点什么",
                style = TextStyle(color = TextGray, fontSize = 13.sp)
            )
        }
        Spacer(modifier = GlanceModifier.defaultWeight())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = GlanceModifier
                    .size(40.dp)
                    .background(ImageProvider(R.drawable.widget_quick_circle))
                    .clickable(openVoice),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.flomo_ic_home_input_mic),
                    contentDescription = "语音",
                    modifier = GlanceModifier.size(18.dp),
                    colorFilter = ColorFilter.tint(TextDark)
                )
            }
            Spacer(modifier = GlanceModifier.width(10.dp))
            Box(
                modifier = GlanceModifier
                    .size(40.dp)
                    .background(ImageProvider(R.drawable.widget_quick_circle))
                    .clickable(openInput),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.flomo_ic_home_agent),
                    contentDescription = "记录",
                    modifier = GlanceModifier.size(18.dp),
                    colorFilter = ColorFilter.tint(TextDark)
                )
            }
        }
    }
}

private fun createNewMemoIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_NEW_MEMO
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

private fun createNewVoiceIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_NEW_VOICE
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

/** 快速记录 · What's on your mind 风 */
class QuickCaptureMindWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickCaptureGlanceWidget(0)
}

/** 快速记录 · memos 绿字风 */
class QuickCaptureBrandWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickCaptureGlanceWidget(1)
}

/** 快速记录 · 写点什么胶囊风 */
class QuickCaptureWriteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickCaptureGlanceWidget(2)
}
