package me.mudkip.moememos.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import me.mudkip.moememos.R

/**
 * 排版照 flomo 5.7.0 的资源表量出来的，不是猜的：
 *
 * - 字号阶梯 `fontTiny 10 / fontTag 11 / fontSmall 12 / fontMedium 14 / fontBodySize 15 /
 *   fontMenu 16 / fontTitle 17 / fontUltraBig 28`
 * - 正文 `BodyMultiDefault`：15sp，`lineSpacingExtra = 4dp`，API 28+ 显式 `lineHeight = 24dp`
 * - 副文 `CaptionMultiDefault`：12sp，`lineHeight = 20dp`
 * - 强调 `BodySingleLineEmphasize`：14sp，`textFontWeight = 600`
 *
 * **字体是 Barlow**。flomo 的 `AppTheme` 里 `android:fontFamily=@font/barlow_regular`，
 * 字体文件就在 APK 的 `assets/fonts/Barlow-Regular.ttf` / `Barlow-SemiBold.ttf`，
 * 已原样拷进 `res/font/`。这就是它数字（1065 / 971 / 2158）和字母偏「DIN 感」的原因：
 * 全局换掉系统 Roboto 之后，数字的字宽、开口形状就跟截图一致了。
 * 中文字形 Barlow 里没有，Android 会自动回落到系统中文字体，与 flomo 的表现相同。
 *
 * 两个关键决定：
 *
 * 1. **letterSpacing 全部归零**。Material3 默认给 bodyLarge 0.5sp、labelSmall 0.5sp 的
 *    字距，那是为拉丁字母调的；中文每字等宽，叠上 tracking 会明显「散开」，长段落尤其糊。
 *    flomo 的样式里没有任何 letterSpacing，我们也不加。
 * 2. **正文 15sp 而不是 16sp**。16sp 配 24sp 行高在中文里偏松，一行装不下多少字；
 *    flomo 用 15/24，行高比 1.6，密而不挤。
 */

/** Barlow：Regular(400) + SemiBold(600)；Bold 也指到 SemiBold——flomo 只有这两个字重。 */
val FlomoBarlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_regular, FontWeight.Light),
    Font(R.font.barlow_regular, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_semibold, FontWeight.Bold),
)

private val Sans = FlomoBarlow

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

    // 正文：笔记内容走 bodyLarge。15sp 字号不变；行高按 flomo 真机卡片实测
    // 逐行墨迹间距 96px@3.5x（≈27.4dp）取 27.5sp（BodyMultiDefault 24sp + lineSpacingExtra 4dp）。
    bodyLarge = style(15, 24).copy(lineHeight = 27.5.sp),
    bodyMedium = style(14, 22),
    bodySmall = style(12, 20),

    labelLarge = style(14, 20, FontWeight.Medium),
    labelMedium = style(12, 16, FontWeight.Medium),
    labelSmall = style(11, 16),
)
