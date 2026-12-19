package me.mudkip.moememos.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Settings(
    val usersList: List<UserData> = emptyList(),
    val currentUser: String = "",
    val appLockEnabled: Boolean = false,
    /** 偏好设置 - 字体大小：笔记正文（bodyLarge/bodyMedium）的缩放倍数：标准 1.0 / 大 1.15 / 特大 1.3。 */
    val memoFontScale: Float = 1f,
    /** 偏好设置 - 首页显示输入框（flomo 同名开关）。 */
    val homeShowInputBar: Boolean = true,
    /** 偏好设置 - 首页快捷入口（首页顶部 AI 洞察/每日回顾/随机漫步三枚胶囊）。 */
    val homeShowShortcuts: Boolean = true,
)
