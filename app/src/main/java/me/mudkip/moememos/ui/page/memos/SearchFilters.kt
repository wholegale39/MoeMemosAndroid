package me.mudkip.moememos.ui.page.memos

import me.mudkip.moememos.R
import me.mudkip.moememos.data.local.entity.MemoEntity
import me.mudkip.moememos.util.extractCustomTags

/**
 * flomo 的快捷搜索把「类型」拆得很细：图片 / 视频 / 语音 是三件不同的事。
 * 之前只有 IMAGE 和 ATTACHMENT（"非图片"），语音和视频都糊在一起，跟 flomo 的六个快捷入口对不上。
 */
enum class SearchTypeFilter(val labelRes: Int) {
    ALL(R.string.search_type_all),
    IMAGE(R.string.search_type_image),
    VIDEO(R.string.search_type_video),
    AUDIO(R.string.search_type_audio),
    LINK(R.string.search_type_link),
    ATTACHMENT(R.string.search_type_attachment),
    UNTAGGED(R.string.search_type_untagged);

    fun matches(memo: MemoEntity): Boolean = when (this) {
        ALL -> true
        IMAGE -> memo.hasResourceMime("image/")
        VIDEO -> memo.hasResourceMime("video/")
        AUDIO -> memo.hasResourceMime("audio/")
        ATTACHMENT -> memo.resources.any { resource ->
            val mime = resource.mimeType?.lowercase().orEmpty()
            mime.isNotEmpty() &&
                !mime.startsWith("image/") &&
                !mime.startsWith("video/") &&
                !mime.startsWith("audio/")
        }
        LINK -> linkPattern.containsMatchIn(memo.content)
        UNTAGGED -> extractCustomTags(memo.content).isEmpty()
    }

    private fun MemoEntity.hasResourceMime(prefix: String) =
        resources.any { it.mimeType?.startsWith(prefix, ignoreCase = true) == true }

    private companion object {
        val linkPattern = Regex("https?://", RegexOption.IGNORE_CASE)
    }
}
