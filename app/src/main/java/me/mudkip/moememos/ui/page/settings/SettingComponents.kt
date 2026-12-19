package me.mudkip.moememos.ui.page.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.mudkip.moememos.R

// flomo 5.7.1 设置页真机实测（魅族 21，1080×2340 @440dpi → 2.75x）：
// 底色 #F9F9F9；白卡 #FFFFFF 圆角 12dp、左右边距 12dp、卡间距 10dp；
// 行高 48dp、行内左右 16dp、图标 16dp #2E2E2E、标题 15sp Medium #2E2E2E、
// 右侧文字 12sp #949494、箭头 16dp #949494；退出登录 #E47571；页脚 12sp #949494。
internal val SettingBg = Color(0xFFF9F9F9)
internal val SettingInk = Color(0xFF2E2E2E)
internal val SettingHint = Color(0xFF9D9D9D)
internal val SettingSub = Color(0xFF949494)
internal val SettingGreen = Color(0xFF30CF79)
internal val SettingRed = Color(0xFFE47571)

/** flomo 设置页的白卡：圆角 12dp，行之间没有分隔线。 */
@Composable
internal fun SettingCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White),
        content = content
    )
}

/** 一张卡里的一行：16dp 图标 + 15sp 标题（可带 12sp 灰色副标题）+ 右侧文字/开关 + 灰色箭头。 */
@Composable
internal fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    icon: ImageVector? = null,
    subtitle: String? = null,
    titleColor: Color = SettingInk,
    iconTint: Color = SettingInk,
    trailingText: String? = null,
    trailingTextSize: TextUnit = 12.sp,
    trailingContent: (@Composable () -> Unit)? = null,
    showChevron: Boolean = true,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled && onClick != null) { onClick?.invoke() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null || icon != null) {
            if (iconRes != null) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = iconTint
                )
            } else {
                Icon(
                    imageVector = icon!!,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = iconTint
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = SettingHint
                )
            }
        }
        if (trailingText != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = trailingText,
                fontSize = trailingTextSize,
                color = SettingSub,
                maxLines = 1
            )
        }
        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailingContent()
        }
        if (showChevron) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                painter = painterResource(R.drawable.flomo_ic_arrow_right),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = SettingSub
            )
        }
    }
}

/**
 * 顶部四宫格快捷入口：flomo 实测卡高 84dp，24dp 图标 + 8dp 间距 + 14sp 标签，
 * 四列等宽、图标和文字各自在列内居中。
 */
@Composable
internal fun SettingShortcut(
    @DrawableRes iconRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = SettingInk
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            color = SettingInk,
            maxLines = 1
        )
    }
}
