package me.mudkip.moememos.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * flomo 5.7.0 的设计 token，直接从其 APK 资源表里读出来的：
 * `color/flomo_green = #30cf79`，`color/colorPrimary = #30cf79`，
 * `color/almost_black = #11181d`，`color/bg_main_input = #fafafa`，
 * 深色模式 `bg_* (night) = #121212 / #202020`。
 *
 * 这里只挑了一条 green 主色阶 + 一条 gray 中性阶 + 少量 brown/red 辅助色，
 * 保持「清新记录工具」的调性，而不是把我们自己的暖橙硬换成绿。
 */

// flomo green 色阶
private val green5 = Color(0xFF05150C)
private val green10 = Color(0xFF092516)
private val green20 = Color(0xFF0C361F)
private val green30 = Color(0xFF18683D)
private val green40 = Color(0xFF397354)
private val green50 = Color(0xFF208950)
private val green60 = Color(0xFF27AA63)
private val green70 = Color(0xFF30CF79)
private val green80 = Color(0xFF8FE5B7)
private val green90 = Color(0xFFCDF3DF)
private val green95 = Color(0xFFE6F9EF)
private val green99 = Color(0xFFF3FCF7)

// flomo gray / 中性色阶
private val gray5 = Color(0xFF121212)
private val gray10 = Color(0xFF202020)
private val gray20 = Color(0xFF2E2E2E)
private val gray25 = Color(0xFF424242)
private val gray50 = Color(0xFF787878)
private val gray60 = Color(0xFF949494)
private val gray70 = Color(0xFFB8B8B8)
private val gray80 = Color(0xFFD4D4D4)
private val gray90 = Color(0xFFEBEBEB)
private val gray95 = Color(0xFFF5F5F5)
private val gray99 = Color(0xFFF9F9F9)

private val brown30 = Color(0xFF50381B)
private val brown40 = Color(0xFF765328)
private val brown80 = Color(0xFFEDCEA6)
private val brown90 = Color(0xFFFAE7CC)
private val red90 = Color(0xFFFFE6E5)

/** flomo 的品牌绿。留作强调色：分享卡片圆点、图表、选中指示器，不承担文字对比度。 */
val FlomoAccent = green70

/** flomo 的近黑，正文色。比纯黑柔和，是它「纸感」的一半来源。 */
val FlomoInk = Color(0xFF11181D)
private val almostBlack = FlomoInk

// 主色之所以用 green50 而不是品牌绿 green70：在浅色底上 #30CF79 压白字的对比度
// 只有 1.9:1，实心按钮上的字会糊。green50 (#208950) 是同一色阶、对比度 4.5:1，
// 视觉上依然是flomo 的绿。
val md_theme_light_primary = green50
val md_theme_light_onPrimary = Color(0xFFFFFFFF)
val md_theme_light_primaryContainer = green90
val md_theme_light_onPrimaryContainer = green10
val md_theme_light_secondary = green40
val md_theme_light_onSecondary = Color(0xFFFFFFFF)
val md_theme_light_secondaryContainer = green95
val md_theme_light_onSecondaryContainer = green20
val md_theme_light_tertiary = brown40
val md_theme_light_onTertiary = Color(0xFFFFFFFF)
val md_theme_light_tertiaryContainer = brown90
val md_theme_light_onTertiaryContainer = Color(0xFF2A1D0E)
val md_theme_light_error = Color(0xFFBA1A1A)
val md_theme_light_onError = Color(0xFFFFFFFF)
val md_theme_light_errorContainer = red90
val md_theme_light_onErrorContainer = Color(0xFF251E1E)
// flomo 5.7.0 真机实测页面底是 #F9F9F9（mainBackground=#fff9f9f9，截图采样 249,249,249），
// 卡片 #FFFFFF 压在它上面仍有层次。之前按 gray95 #F5F5F5 做深了一档。
val md_theme_light_background = gray99
// flomo 的正文色其实是 color/textRegular -> color/gray20 = #2E2E2E，不是 almost_black。
// 卡片背景纯白，正文用 #2E2E2E 才不刺眼；#11181D 那种近黑是标题/图标才用的。
val md_theme_light_onBackground = gray20
val md_theme_light_surface = Color(0xFFFFFFFF)
val md_theme_light_onSurface = gray20
val md_theme_light_surfaceVariant = gray95
// color/textSubtle -> color/gray60 = #949494
val md_theme_light_onSurfaceVariant = gray60
val md_theme_light_outline = gray80
val md_theme_light_outlineVariant = gray90
val md_theme_light_surfaceContainerLowest = Color(0xFFFFFFFF)
val md_theme_light_surfaceContainerLow = gray99
val md_theme_light_surfaceContainer = gray95
val md_theme_light_surfaceContainerHigh = gray90
val md_theme_light_surfaceContainerHighest = gray90
val md_theme_light_inverseOnSurface = gray95
val md_theme_light_inverseSurface = Color(0xFF2E2E2E)
val md_theme_light_inversePrimary = green80
val md_theme_light_shadow = Color(0xFF000000)
val md_theme_light_scrim = Color(0xFF000000)
val md_theme_light_surfaceTint = green50

val md_theme_dark_primary = green70
val md_theme_dark_onPrimary = green5
val md_theme_dark_primaryContainer = green30
val md_theme_dark_onPrimaryContainer = green90
val md_theme_dark_secondary = green80
val md_theme_dark_onSecondary = green20
val md_theme_dark_secondaryContainer = green40
val md_theme_dark_onSecondaryContainer = green95
val md_theme_dark_tertiary = brown80
val md_theme_dark_onTertiary = Color(0xFF2A1D0E)
val md_theme_dark_tertiaryContainer = brown30
val md_theme_dark_onTertiaryContainer = brown90
val md_theme_dark_error = Color(0xFFFFB4AB)
val md_theme_dark_onError = Color(0xFF690005)
val md_theme_dark_errorContainer = Color(0xFF93000A)
val md_theme_dark_onErrorContainer = red90
val md_theme_dark_background = gray5
val md_theme_dark_onBackground = gray90
val md_theme_dark_surface = gray5
val md_theme_dark_onSurface = gray90
val md_theme_dark_surfaceVariant = gray20
val md_theme_dark_onSurfaceVariant = gray70
val md_theme_dark_outline = gray50
val md_theme_dark_outlineVariant = gray25
val md_theme_dark_surfaceContainerLowest = Color(0xFF0A0A0A)
val md_theme_dark_surfaceContainerLow = gray5
val md_theme_dark_surfaceContainer = Color(0xFF1A1A1A)
val md_theme_dark_surfaceContainerHigh = gray10
val md_theme_dark_surfaceContainerHighest = gray20
val md_theme_dark_inverseOnSurface = gray10
val md_theme_dark_inverseSurface = gray90
val md_theme_dark_inversePrimary = green50
val md_theme_dark_shadow = Color(0xFF000000)
val md_theme_dark_scrim = Color(0xFF000000)
val md_theme_dark_surfaceTint = green70

val seed = green50
