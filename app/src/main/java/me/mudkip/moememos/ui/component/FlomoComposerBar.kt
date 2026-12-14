package me.mudkip.moememos.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
 * 参数取自 flomo 5.7.0 的 `fragment_main.xml` + 资源表：
 *
 * | token | 值 |
 * |---|---|
 * | `hl_cornerRadius` | 24dp |
 * | `hl_layoutBackground` | `#F7FFFFFF`（97% 白） |
 * | `hl_shadowLimit` / `hl_shadowColor` | 16dp / 极低 alpha 纯黑 |
 * | `homeAddButton` | `InputToolButton`，图标 `ic_home_input_plus` **20dp** |
 * | `homeInputHint` | 15sp，`textSubtle` = gray50 #949494 |
 * | `homeVoiceButton` | ImageButton **48dp**、`background=ripple_light_borderless`、padding 14dp、图标 `ic_home_input_mic` 20dp |
 *
 * 右侧那颗**描白圈的圆形按钮**是 flomo 的「快速记录」，和左侧胶囊是两个独立入口：
 * 胶囊点开是底部发笔记弹层，圆点也是同一个弹层，但位置更靠近拇指。
 */
@Composable
fun FlomoComposerBar(
    hint: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMicClick: (() -> Unit)? = null,
    onQuickClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(24.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = shape,
                    clip = false,
                    // M3 默认给阴影染 primary，白卡会泛绿。flomo 的阴影是纯黑低 alpha。
                    ambientColor = Color(0x1F000000),
                    spotColor = Color(0x1F000000)
                )
                .clip(shape)
                // floating_composer_fill = #F7FFFFFF
                .background(Color(0xF7FFFFFF))
                // 97% 白压在白卡上等于没有边界，底下的笔记文字会「透」到输入框里。
                // flomo 实测描边是 #EDEDED，1dp，跟着 24dp 圆角走。
                .border(1.dp, Color(0xFFEDEDED), shape)
                .clickable(onClick = onClick)
                .padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // homeAddButton：20dp 的「+」，点击区 40dp
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_home_input_plus),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            // homeVoiceButton：48dp 点击区、20dp 图形、无底色的水波纹
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = false, radius = 22.dp),
                        onClick = { (onMicClick ?: onClick).invoke() }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_home_input_mic),
                    contentDescription = stringResource(R.string.voice_input),
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // 右侧圆形「快速记录」：白底 + 一圈浅灰描边
        Box(
            modifier = Modifier
                .size(52.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = Color(0x14000000),
                    spotColor = Color(0x14000000)
                )
                .clip(CircleShape)
                .background(Color.White)
                .border(1.dp, Color(0xFFEDEDED), CircleShape)
                .clickable(onClick = onQuickClick ?: onClick),
            contentAlignment = Alignment.Center
        ) {
            // 截图里这颗圆里是一支笔（快速记录），不是「+」——「+」在左侧胶囊里
            Icon(
                painter = painterResource(R.drawable.flomo_ic_lucide_pencil),
                contentDescription = stringResource(R.string.composer_more_tools),
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
