package me.mudkip.moememos.data.service

import me.mudkip.moememos.data.model.MemoRepresentable
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A memo the model considers connected to the current one, with a one-line reason. */
data class AiRelatedMemo(
    val memo: MemoRepresentable,
    val reason: String,
)

/**
 * What the model understood from a free-form search sentence, translated into the
 * filters the list already supports.
 */
data class AiSearchPlan(
    val keywords: List<String>,
    val tag: String?,
    val days: Int?,
    val type: String,
    val explanation: String,
)

/**
 * Higher level AI helpers built on [LlmService]: memo insight, related memo discovery,
 * and natural language search planning. All calls degrade gracefully — callers get an
 * exception and show a message instead of a broken screen.
 */
class MemoAiService(private val llm: LlmService = LlmService()) {

    suspend fun insight(settings: AiSettings, memo: MemoRepresentable): String {
        return llm.transform(settings, INSIGHT_SYSTEM, memoBlock(memo))
    }

    suspend fun related(
        settings: AiSettings,
        memo: MemoRepresentable,
        candidates: List<MemoRepresentable>,
    ): List<AiRelatedMemo> {
        if (candidates.isEmpty()) return emptyList()
        val limited = candidates.take(MAX_CANDIDATES)
        val input = buildString {
            appendLine("当前笔记：")
            appendLine(memoBlock(memo))
            appendLine()
            appendLine("候选笔记（序号 | 日期 | 内容）：")
            limited.forEachIndexed { index, candidate ->
                appendLine("${index + 1} | ${dateOf(candidate.date)} | ${preview(candidate.content)}")
            }
        }
        val raw = llm.transform(settings, RELATED_SYSTEM, input)
        return parseRelated(raw, limited)
    }

    suspend fun planSearch(
        settings: AiSettings,
        query: String,
        tags: List<String>,
    ): AiSearchPlan {
        val input = buildString {
            appendLine("今天的日期：${dateOf(Instant.now())}")
            appendLine("用户的问题：${query.trim()}")
            appendLine("已有标签：${tags.take(60).joinToString(" ") { "#$it" }.ifBlank { "（无）" }}")
        }
        val raw = llm.transform(settings, SEARCH_SYSTEM, input)
        return parseSearchPlan(raw, query)
    }

    private fun memoBlock(memo: MemoRepresentable): String = buildString {
        appendLine("日期：${dateOf(memo.date)}")
        val tags = TAG_REGEX.findAll(memo.content).map { it.value }.toList()
        if (tags.isNotEmpty()) appendLine("标签：${tags.joinToString(" ")}")
        if (memo.resources.isNotEmpty()) appendLine("附件：${memo.resources.size} 个")
        appendLine("正文：")
        append(memo.content.take(MAX_MEMO_CHARS))
    }

    private fun parseRelated(raw: String, candidates: List<MemoRepresentable>): List<AiRelatedMemo> {
        val array = extractArray(raw) ?: return emptyList()
        val result = mutableListOf<AiRelatedMemo>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val index = item.optInt("index", -1)
            val reason = item.optString("reason").trim()
            val candidate = candidates.getOrNull(index - 1) ?: continue
            if (result.none { it.memo.remoteId == candidate.remoteId }) {
                result.add(AiRelatedMemo(candidate, reason.ifBlank { "内容上有呼应" }))
            }
        }
        return result.take(MAX_RELATED)
    }

    private fun parseSearchPlan(raw: String, fallbackQuery: String): AiSearchPlan {
        val json = extractObject(raw)
        if (json == null) {
            return AiSearchPlan(
                keywords = fallbackQuery.trim().split(Regex("\\s+")).filter { it.isNotBlank() },
                tag = null,
                days = null,
                type = "all",
                explanation = fallbackQuery.trim(),
            )
        }
        val keywords = json.optJSONArray("keywords")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf(String::isNotBlank) }
        } ?: emptyList()
        val tag = json.optString("tag").trim().removePrefix("#").takeIf { it.isNotBlank() && it != "null" }
        val days = json.optInt("days", 0).takeIf { it in 1..3650 }
        val type = json.optString("type").lowercase(Locale.getDefault())
            .takeIf { it in SEARCH_TYPES } ?: "all"
        val explanation = json.optString("explanation").trim().ifBlank {
            listOfNotNull(
                keywords.takeIf { it.isNotEmpty() }?.joinToString(" "),
                tag?.let { "#$it" },
                days?.let { "最近 ${it} 天" },
            ).joinToString(" · ").ifBlank { fallbackQuery.trim() }
        }
        return AiSearchPlan(keywords, tag, days, type, explanation)
    }

    private fun extractObject(raw: String): JSONObject? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching { JSONObject(raw.substring(start, end + 1)) }.getOrNull()
    }

    private fun extractArray(raw: String): JSONArray? {
        val start = raw.indexOf('[')
        val end = raw.lastIndexOf(']')
        if (start < 0 || end <= start) return null
        return runCatching { JSONArray(raw.substring(start, end + 1)) }.getOrNull()
    }

    private fun dateOf(instant: Instant): String =
        DATE_FORMATTER.format(instant.atZone(ZoneId.systemDefault()))

    private fun preview(content: String): String =
        content.replace(Regex("\\s+"), " ").trim().take(PREVIEW_CHARS)

    companion object {
        private const val MAX_CANDIDATES = 40
        private const val MAX_RELATED = 5
        private const val MAX_MEMO_CHARS = 2000
        private const val PREVIEW_CHARS = 90
        private val DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        private val TAG_REGEX = Regex("#[\\p{L}\\p{N}_\\-/]+")
        private val SEARCH_TYPES = setOf("all", "image", "link", "attachment", "untagged")

        private val INSIGHT_SYSTEM = """
            你是一位安静、敏锐的笔记观察者。用户会给你一条他自己写过的笔记（可能很短）。
            请用与笔记相同的语言，说出三件事：这条笔记真正在意的什么；它背后可能没说出口的处境；一句温和、不说教的提醒。
            要求：不超过 120 字，用连贯的一段话，不要分点，不要复述原文，不要编造笔记里没有的事实。
        """.trimIndent()

        private val RELATED_SYSTEM = """
            你会看到一条"当前笔记"和一份"候选笔记"列表，每行是「序号 | 日期 | 内容」。
            请找出与当前笔记在主题、情绪或思考脉络上真正相通的候选，最多 5 条，按相关度从高到低排序。
            只输出 JSON，格式：{"items":[{"index":3,"reason":"一句话说明为什么相通"}]}
            规则：index 必须是候选列表里的序号；reason 用与笔记相同的语言，20 字以内；宁缺毋滥，没有相通的就输出 {"items":[]}。
        """.trimIndent()

        private val SEARCH_SYSTEM = """
            你是搜索意图解析器。用户会用一句自然语言描述想找的笔记，你要把它翻译成过滤条件。
            只输出 JSON，不要任何解释，格式：
            {"keywords":["词1","词2"],"tag":"标签名或空字符串","days":30,"type":"all","explanation":"一句中文说明"}
            规则：
            - keywords：2~4 个最有区分度的关键词，去掉"找一下""关于""我写过的"这类虚词；同义词只留一个。
            - tag：只有当用户明确提到某个标签或明显指向已有标签时才填，必须从"已有标签"里原样选取，否则留空字符串。
            - days：用户提到时间范围时换算成天数（"上个月"=30，"最近一周"=7，"去年"=365，"今年"按距今天数算），没提就填 0。
            - type：all / image（找图片）/ link（找带链接的）/ attachment（找带附件的）/ untagged（找没打标签的）。
            - explanation：不超过 20 字，说明你把这句话理解成了什么。
        """.trimIndent()
    }
}
