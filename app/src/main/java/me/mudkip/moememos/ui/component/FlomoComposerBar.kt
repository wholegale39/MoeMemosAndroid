package me.mudkip.moememos.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * flomo 首页常驻的浮动输入条。
 *
 * 参数直接取自 flomo 5.7.0 的 `fragment_main.xml` 与资源表：
 *
 * | token | 值 |
 * |---|---|
 * | `dimen/floatingComposerBarHeight` | 80dp |
 * | `dimen/floatingComposerCornerRadius` | 24dp |
 * | `dimen/floatingComposerHorizontalMargin` | 8dp |
 * | `dimen/floatingComposerTopMargin` | 4dp |
 * | `dimen/floatingComposerShadowLimit` | 16dp |
 * | `color/floating_composer_fill` | #F7FFFFFF |
 * | `dimen/fontBodySize` | 15sp（占位文字） |
 * | 右侧圆形按钮 | 48dp，图标 20dp |
 *
 * 注意 flomo 这条是**浮在列表之上**的（列表能滑到它底下，靠一层渐变
 * `drawable/home_composer_shadow` 做遮罩）。这里用 Scaffold bottomBar 占位，
 * 少一点「压着内容」的通透感，但换来列表最后一条不会被永久遮住。
 */
@Composable
fun FlomoComposerBar(
    hint: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            // floatingComposerTopMargin = 4dp；左右 8dp 让卡片和列表卡片（12dp）错开一点，
            // flomo 也是这两个数不一样。
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .padding(bottom = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = shape,
                    clip = false,
                    // M3 默认给阴影染 primary 色，白卡会泛绿。flomo 的阴影是纯粹的黑，
                    // 只是 alpha 很低（floating_control_shadow）。
                    ambientColor = Color(0x1F000000),
                    spotColor = Color(0x1F000000)
                )
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .clickable(onClick = onClick)
                .padding(start = 20.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.EditNote,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.ArrowUpward,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}
