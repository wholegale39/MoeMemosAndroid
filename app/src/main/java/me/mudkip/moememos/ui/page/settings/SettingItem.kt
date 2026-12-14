package me.mudkip.moememos.ui.page.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 设置项，度量照 flomo 的 `layout/setting_menu`：
 *
 * | 元素 | flomo 实测 |
 * |---|---|
 * | 内边距 | 左右 16dp、上下 12dp（`paddingMedium`） |
 * | 前置图标 | 容器 26×16，图标 20dp，右侧再留 10dp |
 * | 主文字 | Din 15sp |
 * | 右侧 | 说明文字 15sp `#9D9D9D` + `ic_setting_arrow` |
 * | 背景 | `bg_setting_menu`：白卡 |
 *
 * 这里把每一项做成独立圆角卡片（左右 12dp 外边距、圆角 12dp）：页面底是
 * gray99，卡片不描边就分不清行。
 */
@Composable
fun SettingItem(
    icon: ImageVector,
    text: String,
    subtitle: String? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
    large: Boolean = false,
    onClick: () -> Unit,
) {
    val contentDescription = if (subtitle.isNullOrBlank()) text else "$text, $subtitle"
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (large) 68.dp else 50.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(if (large) 24.dp else 20.dp),
                tint = if (enabled) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.56f)
                }
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text,
                    fontSize = if (large) 17.sp else 15.sp,
                    fontWeight = if (large) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.56f)
                    }
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        fontSize = 12.sp,
                        color = if (enabled) {
                            MaterialTheme.colorScheme.outline
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.56f)
                        },
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            trailingIcon?.invoke()
        }
    }
}

/** 设置页的分组标题：flomo 用的是 `color/gold` #DCD1BA、12sp 粗体。 */
@Composable
fun SettingSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = SettingGroupGold,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 26.dp, end = 16.dp, top = 18.dp, bottom = 6.dp)
    )
}

/** `color/gold` = #DCD1BA。 */
private val SettingGroupGold = Color(0xFFDCD1BA)
