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
    /** 偏好设置 - 首页显示 AI 洞察入口（只控制第一枚胶囊）。 */
    val homeShowInsightEntry: Boolean = true,
    /** 偏好设置 - 行高：笔记正文行高倍率（0.9 紧凑 / 1.0 经典 / 1.15 宽松）。 */
    val memoLineHeightScale: Float = 1f,
    /** 偏好设置 - 显示笔记来源：卡头显示来源小标签。 */
    val showMemoSource: Boolean = false,
    /** 本地记录的笔记来源：memo.identifier -> 来源代码（composer/voice/editor/quick/ai/...）。 */
    val memoSources: Map<String, String> = emptyMap(),
    /** 首页下拉菜单「排序方式」：0 创建时间从新到旧，1 从旧到新。 */
    val memoSortOrder: Int = 0,
    /** 首页下拉菜单「笔记来源」筛选：all 或来源代码。 */
    val memoSourceFilter: String = "all",
)
