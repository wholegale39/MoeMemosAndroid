package me.mudkip.moememos.data.model

import kotlinx.serialization.Serializable
import java.net.URI

@Serializable
data class MemosAccount(
    val host: String = "",
    val accessToken: String = "",
    val name: String = "",
    val avatarUrl: String = "",
    val startDateEpochSecond: Long = 0L,
    val defaultVisibility: String = MemoVisibility.PRIVATE.name,
    val accountLabel: String = "",
    val remoteIdentifier: String = "",
)

fun MemosAccount.displayTitle(): String {
    val label = accountLabel.trim()
    if (label.isNotEmpty()) return label
    val n = name.trim()
    if (n.isNotEmpty()) return n
    // 没填备注、服务器也没回昵称时，用 remoteIdentifier（如 users/wch）的最后一段兜底，
    // 设置页资料卡就能像 flomo 一样显示用户名而不是域名。
    val remote = remoteIdentifier.trim().trimEnd('/').substringAfterLast('/')
    if (remote.isNotEmpty() && remote != "users") return remote
    val h = host.trim()
    if (h.isEmpty()) return ""
    return try {
        URI(h).host ?: h
    } catch (_: Exception) {
        h
    }
}
