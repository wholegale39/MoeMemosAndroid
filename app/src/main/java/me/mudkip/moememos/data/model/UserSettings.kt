package me.mudkip.moememos.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class MemoEditGesture {
    NONE,
    SINGLE,
    DOUBLE,
    LONG,
}

@Serializable
data class UserSettings(
    val draft: String = "",
    val acceptedUnsupportedSyncVersions: List<String> = emptyList(),
    val editGesture: MemoEditGesture = MemoEditGesture.NONE,
    val dailyReviewReminderEnabled: Boolean = false,
    val dailyReviewReminderHour: Int = 21,
    val dailyReviewReminderMinute: Int = 0,
    // 侧边栏的「置顶标签」/ 手排顺序 / 标签图标都只有 UI 意义，
    // memos 服务端没有对应字段，所以存在本地偏好里。
    val pinnedTags: List<String> = emptyList(),
    val tagOrder: List<String> = emptyList(),
    /** tag -> emoji，flomo 的「编辑名称和图标」里的图标。 */
    val tagEmojis: Map<String, String> = emptyMap(),
)
