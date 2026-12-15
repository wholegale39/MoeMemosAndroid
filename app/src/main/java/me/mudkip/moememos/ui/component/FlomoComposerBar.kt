package me.mudkip.moememos.ui.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.mudkip.moememos.R

/**
 * flomo 首页常驻的浮动输入条。
 *
 * 全部尺寸取自 5.7.0 的 `fragment_main.xml` + `values/dimens.xml`：
 *
 * | token | 值 | 用途 |
 * |---|---|---|
 * | `floatingComposerBarHeight` | 80dp | **整条触摸区**（含 16dp 阴影余量） |
 * | `floatingComposerContentHeight` | **48dp** | **可见胶囊 / 圆球的高度与宽度** |
 * | `floatingComposerCornerRadius` | 24dp | 胶囊与圆球同一个半径（= 48/2，全圆） |
 * | `floatingComposerHorizontalMargin` | 8dp | 左右外边距 |
 * | `floatingComposerTopMargin` | 4dp | 上外边距 |
 * | `floatingComposerActionPadding` | 14dp | 麦克风的 48dp 点击区留白（20dp 图形） |
 * | `lineWidth` | 0.5dp | 描边 |
 * | `floating_composer_stroke` | `#1A000000` | 描边颜色（不是 #EDEDED） |
 *
 * 上一版把胶囊和右侧圆球都做成了 52dp，比 flomo 的 48dp 胖一圈，
 * 屏幕上就显得「球太宽」。这一版两处都收回 48dp。
 *
 * 交互也和 flomo 对齐：
 * * 点胶囊 → 底部发笔记弹层；
 * * 点左侧「+」→ **加图片 / 视频 / 附件**（flomo 的 `homeAddButton` 走的是附件选择，不是新建笔记）；
 * * 点麦克风 → 本机录音；
 * * 长按胶囊 → 直接录音（提示语就是「点击新建笔记或长按语音」）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FlomoComposerBar(
    hint: String,
    onOpen: () -> Unit,
    onAdd: () -> Unit,
    onMic: () -> Unit,
    modifier: Modifier = Modifier,
    onQuick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(24.dp)
    val stroke = Color(0x1A000000)
    // flomo 5.7.0 真机 bounds（1320×2868 @3.5x）：
    // 胶囊 84..1040px、右侧圆 1068..1236px、高 168px（48dp），底部留白 148px（42dp）。
    // 即左右屏边距 24dp（不是 8dp）、胶囊与圆间隔 8dp、输入区两枚图标各占 48dp。
    val iconTint = Color(0xFF454545)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = shape,
                    clip = false,
                    // M3 默认给阴影染 primary，白卡会泛绿。flomo 的阴影是纯黑低 alpha。
                    ambientColor = Color(0x14000000),
                    spotColor = Color(0x14000000)
                )
                .clip(shape)
                // floating_composer_backdrop_fill：97% 白
                .background(Color(0xF7FFFFFF))
                .border(0.5.dp, stroke, shape)
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpen,
                    onLongClick = onMic
                )
                .padding(horizontal = 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // homeAddButton：48dp 点击区，20dp 的「+」；点它是「添加照片/视频/附件」
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_home_input_plus),
                    contentDescription = stringResource(R.string.composer_add_attachment),
                    modifier = Modifier.size(20.dp),
                    tint = iconTint
                )
            }
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFF949494),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            // homeVoiceButton：48dp 点击区 → 20dp 图形、无水波纹底色
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = false, radius = 22.dp),
                        onClick = onMic
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_home_input_mic),
                    contentDescription = stringResource(R.string.voice_input),
                    modifier = Modifier.size(20.dp),
                    tint = iconTint
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // homeAgentButton：和胶囊同高同宽 48dp 的圆，同一圈 #1A000000 描边
        Box(
            modifier = Modifier
                .size(48.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = Color(0x14000000),
                    spotColor = Color(0x14000000)
                )
                .clip(CircleShape)
                .background(Color.White)
                .border(0.5.dp, stroke, CircleShape)
                .clickable(onClick = onQuick ?: onOpen),
            contentAlignment = Alignment.Center
        ) {
            // flomo 这里是「AI Agent」对话气泡+四角星图标（ic_home_agent），不是铅笔
            Icon(
                painter = painterResource(R.drawable.flomo_ic_home_agent),
                contentDescription = stringResource(R.string.widget_insight_shortcut),
                modifier = Modifier.size(20.dp),
                tint = iconTint
            )
        }
    }
}
