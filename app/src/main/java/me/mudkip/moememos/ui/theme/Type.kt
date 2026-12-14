package me.mudkip.moememos.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 排版照 flomo 5.7.0 的资源表量出来的，不是猜的：
 *
 * - 字号阶梯 `fontTiny 10 / fontTag 11 / fontSmall 12 / fontMedium 14 / fontBodySize 15 /
 *   fontMenu 16 / fontTitle 17 / fontUltraBig 28`
 * - 正文 `BodyMultiDefault`：15sp，`lineSpacingExtra = 4dp`，API 28+ 显式 `lineHeight = 24dp`
 * - 副文 `CaptionMultiDefault`：12sp，`lineHeight = 20dp`
 * - 强调 `BodySingleLineEmphasize`：14sp，`textFontWeight = 600`
 *
 * 两个关键决定：
 *
 * 1. **letterSpacing 全部归零**。Material3 默认给 bodyLarge 0.5sp、labelSmall 0.5sp 的
 *    字距，那是为拉丁字母调的；中文每字等宽，叠上 tracking 会明显「散开」，长段落尤其糊。
 *    flomo 的样式里没有任何 letterSpacing，我们也不加。
 * 2. **正文 15sp 而不是 16sp**。16sp 配 24sp 行高在中文里偏松，一行装不下多少字；
 *    flomo 用 15/24，行高比 1.6，密而不挤。
 */

private val Sans = FontFamily.Default

private fun style(
    size: Int,
    lineHeight: Int,
    weight: FontWeight = FontWeight.Normal,
) = TextStyle(
    fontFamily = Sans,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = 0.sp,
)

val Typography = Typography(
    // 大标题：仅用于空状态、年度统计这类场合
    displaySmall = style(28, 36, FontWeight.SemiBold),
    headlineLarge = style(28, 36, FontWeight.SemiBold),
    headlineMedium = style(22, 30, FontWeight.SemiBold),
    headlineSmall = style(20, 28, FontWeight.SemiBold),

    // 页面标题 / 弹窗标题
    titleLarge = style(17, 24, FontWeight.SemiBold),
    titleMedium = style(16, 24, FontWeight.Medium),
    titleSmall = style(15, 22, FontWeight.Medium),

    // 正文：笔记内容走 bodyLarge
    bodyLarge = style(15, 24),
    bodyMedium = style(14, 22),
    bodySmall = style(12, 20),

    labelLarge = style(14, 20, FontWeight.Medium),
    labelMedium = style(12, 16, FontWeight.Medium),
    labelSmall = style(11, 16),
)
