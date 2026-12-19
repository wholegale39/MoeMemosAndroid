package me.mudkip.moememos.util

import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import org.intellij.markdown.parser.MarkdownParser

private val customTagPattern = Regex("#([^\\s#]+)")
private val customTagExcludedTypes = setOf(
    MarkdownElementTypes.CODE_BLOCK,
    MarkdownElementTypes.CODE_FENCE,
    MarkdownElementTypes.CODE_SPAN,
    MarkdownTokenTypes.CODE_LINE,
    MarkdownTokenTypes.CODE_FENCE_CONTENT,
    MarkdownElementTypes.LINK_DEFINITION,
    MarkdownElementTypes.INLINE_LINK,
    MarkdownElementTypes.FULL_REFERENCE_LINK,
    MarkdownElementTypes.SHORT_REFERENCE_LINK,
    MarkdownElementTypes.LINK_DESTINATION,
    MarkdownElementTypes.LINK_TEXT,
    MarkdownElementTypes.LINK_LABEL,
    MarkdownElementTypes.LINK_TITLE,
    MarkdownElementTypes.AUTOLINK,
    MarkdownElementTypes.IMAGE,
    MarkdownTokenTypes.URL,
    MarkdownTokenTypes.AUTOLINK,
    MarkdownTokenTypes.EMAIL_AUTOLINK,
    GFMTokenTypes.GFM_AUTOLINK
)

internal fun findCustomTagMatches(text: String): Sequence<MatchResult> {
    return customTagPattern.findAll(text)
}

internal fun getCustomTagName(matchResult: MatchResult): String {
    return matchResult.groupValues[1]
}

internal fun isCustomTagSupportedNode(node: ASTNode): Boolean {
    return !hasAncestorOfType(node, customTagExcludedTypes)
}

internal fun hasAncestorOfType(node: ASTNode, types: Set<IElementType>): Boolean {
    var currentNode: ASTNode? = node
    while (currentNode != null) {
        if (currentNode.type in types) {
            return true
        }
        currentNode = currentNode.parent
    }
    return false
}

fun extractCustomTags(markdownText: String): Set<String> {
    // Fast path: parsing builds a full AST, which is wasteful for the many
    // memos that cannot contain a tag at all (tag scan / untagged filters /
    // stats all call this per memo).
    if ('#' !in markdownText) {
        return emptySet()
    }
    val parsedTree = MarkdownParser(GFMFlavourDescriptor()).parse(MarkdownElementTypes.MARKDOWN_FILE, markdownText)
    val tags = HashSet<String>()

    findCustomTagMatches(markdownText).forEach { result ->
        val startPosition = result.range.first
        val node = parsedTree.findNodeAtPosition(startPosition)

        if (node != null && isCustomTagSupportedNode(node)) {
            tags.add(getCustomTagName(result))
        }
    }

    return tags
}

/**
 * Matches memo-reference links written as [[target]], where [target] is a memo
 * resource name (e.g. "memos/123") or any bare id / snippet used to look the
 * memo up. Mirrors the custom-tag matching used for #tags.
 */
private val memoLinkPattern = Regex("\\[\\[([^\\]\\n]+)\\]\\]")

/** 发笔记格式条写出的下划线与文字背景色（flomo 风格的所见即所得，渲染时隐藏标记本身）。 */
private val underlineLinkPattern = Regex("\\+\\+([^+\\n]+?)\\+\\+")
private val highlightLinkPattern = Regex("==([^=\\n]+?)==")

internal fun findUnderlineMatches(text: String): Sequence<MatchResult> {
    return underlineLinkPattern.findAll(text)
}

internal fun findHighlightMatches(text: String): Sequence<MatchResult> {
    return highlightLinkPattern.findAll(text)
}

internal fun findMemoLinkMatches(text: String): Sequence<MatchResult> {
    return memoLinkPattern.findAll(text)
}

internal fun getMemoLinkTarget(matchResult: MatchResult): String {
    return matchResult.groupValues[1].trim()
}

internal fun isMemoLinkSupportedNode(node: ASTNode): Boolean {
    return !hasAncestorOfType(node, customTagExcludedTypes)
}

/**
 * Extracts the list of [[target]] link targets contained in [markdownText],
 * skipping any that appear inside code spans/blocks, links, etc.
 */
fun extractMemoLinks(markdownText: String): List<String> {
    // Fast path — see extractCustomTags.
    if ("[[" !in markdownText) {
        return emptyList()
    }
    val parsedTree = MarkdownParser(GFMFlavourDescriptor()).parse(MarkdownElementTypes.MARKDOWN_FILE, markdownText)
    val targets = LinkedHashSet<String>()

    findMemoLinkMatches(markdownText).forEach { result ->
        val startPosition = result.range.first
        val node = parsedTree.findNodeAtPosition(startPosition)
        val target = getMemoLinkTarget(result)
        if (node != null && target.isNotEmpty() && isMemoLinkSupportedNode(node)) {
            targets.add(target)
        }
    }

    return targets.toList()
}

fun ASTNode.findNodeAtPosition(position: Int): ASTNode? {
    if (position in startOffset until endOffset) {
        for (child in children) {
            val childNode = child.findNodeAtPosition(position)
            if (childNode != null) {
                return childNode
            }
        }
        return this
    }
    return null
}
