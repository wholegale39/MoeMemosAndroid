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

    /**
     * flomo 的「AI 洞察」：不是看单条笔记，而是把一段时间里的一批笔记当成一个整体，
     * 让模型说出这段时间在反复关心什么。返回的是可直接展示的纯文本，
     * 首行作为标题（`【标题】` 形式也兼容），其余作为正文段落。
     */
    suspend fun insightForRange(
        settings: AiSettings,
        memos: List<MemoRepresentable>,
        rangeLabel: String,
    ): String {
        if (memos.isEmpty()) throw IllegalArgumentException("No memos in range")
        val input = buildString {
            appendLine("时间范围：$rangeLabel")
            appendLine("笔记数量：${memos.size}")
            appendLine()
            memos.take(MAX_RANGE_MEMOS).forEachIndexed { index, memo ->
                appendLine("${index + 1} | ${dateOf(memo.date)} | ${preview(memo.content)}")
            }
        }
        return llm.transform(settings, RANGE_INSIGHT_SYSTEM, input)
    }

    /**
     * flomo 的「AI 洞察」视角卡：同一个时间窗口的一批笔记，换一个视角问它一遍。
     * [focus] 是数据层的一句视角说明（例如「找出笔记里反复出现的主题与情绪」），
     * 模型会严格按这段话去读这批笔记。返回格式和 [insightForRange] 一样：首行短标题 + 空行 + 正文。
     */
    suspend fun insightForPerspective(
        settings: AiSettings,
        memos: List<MemoRepresentable>,
        perspective: String,
        focus: String,
    ): String {
        if (memos.isEmpty()) throw IllegalArgumentException("No memos in range")
        val input = buildString {
            appendLine("视角：$perspective")
            appendLine("笔记数量：${memos.size}")
            appendLine()
            memos.take(MAX_RANGE_MEMOS).forEachIndexed { index, memo ->
                appendLine("${index + 1} | ${dateOf(memo.date)} | ${preview(memo.content)}")
            }
        }
        val system = PERSPECTIVE_INSIGHT_SYSTEM.replace("{focus}", focus.trim())
        return llm.transform(settings, system, input)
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
        private const val MAX_RANGE_MEMOS = 120
        private val DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        private val TAG_REGEX = Regex("#[\\p{L}\\p{N}_\\-/]+")
        private val SEARCH_TYPES = setOf("all", "image", "link", "attachment", "untagged")

        private val INSIGHT_SYSTEM = """
            你是一位安静、敏锐的笔记观察者。用户会给你一条他自己写过的笔记（可能很短）。
            请用与笔记相同的语言，说出三件事：这条笔记真正在意的什么；它背后可能没说出口的处境；一句温和、不说教的提醒。
            要求：不超过 120 字，用连贯的一段话，不要分点，不要复述原文，不要编造笔记里没有的事实。
        """.trimIndent()

        private val RANGE_INSIGHT_SYSTEM = """
            你是一位安静、敏锐的笔记观察者。用户会给你一段时间内他自己写的一批笔记，
            每行是「序号 | 日期 | 内容摘要」。
            请用与笔记相同的语言，写一段属于这段时间的洞察，包含三件事：
            这段时间在反复关心什么；有什么变化或反复出现的情绪；一句温和、不说教的提醒。
            要求：
            - 第一行只写一个 8 字以内的短标题，不要加「标题：」之类的字样。
            - 空一行，然后写正文，不超过 200 字，分 2~3 个自然段，不要用列表符号。
            - 不要复述原文，不要编造笔记里没有的事实，不要用「您」。
        """.trimIndent()

        private val PERSPECTIVE_INSIGHT_SYSTEM = """
            你是一位安静、敏锐的笔记观察者。用户会给你一段时间内他自己写的一批笔记，
            每行是「序号 | 日期 | 内容摘要」。
            这次的视角要求是：{focus}
            请用与笔记相同的语言，严格按这个视角写一段洞察。要求：
            - 第一行只写一个 8 字以内的短标题，不要加「标题：」之类的字样。
            - 空一行，然后写正文，不超过 200 字，分 2~3 个自然段，不要用列表符号。
            - 不要复述原文，不要编造笔记里没有的事实，不要用「您」。
            - 如果笔记不足以支撑这个视角，就诚实说明目前还没看到什么，并给一句温和的提醒。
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
