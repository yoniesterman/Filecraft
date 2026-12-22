package com.scriptedgenius.filemanager.ui.screens.preview

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class BulletItem(val text: String, val checked: Boolean? = null) : MarkdownBlock
    data class NumberedItem(val number: String, val text: String) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock
    data object HorizontalRule : MarkdownBlock
}

object MarkdownParser {

    fun parse(markdown: String): List<MarkdownBlock> {
        val rawLines = markdown.replace("\r\n", "\n").split('\n')
        val blocks = mutableListOf<MarkdownBlock>()
        var i = 0

        while (i < rawLines.size) {
            val line = rawLines[i]
            val trimmed = line.trim()

            // Blank line
            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // Fenced code block ```
            if (trimmed.startsWith("```")) {
                val lang = trimmed.removePrefix("```").trim()
                val codeLines = mutableListOf<String>()
                i++
                while (i < rawLines.size && !rawLines[i].trim().startsWith("```")) {
                    codeLines.add(rawLines[i])
                    i++
                }
                i++ // consume closing fence
                blocks.add(MarkdownBlock.CodeBlock(lang, codeLines.joinToString("\n")))
                continue
            }

            // Horizontal rule
            if (trimmed.matches(Regex("""^([-*_])(\s*\1){2,}$"""))) {
                blocks.add(MarkdownBlock.HorizontalRule)
                i++
                continue
            }

            // Heading # .. ######
            val headingMatch = Regex("""^(#{1,6})\s+(.*)$""").find(trimmed)
            if (headingMatch != null) {
                val level = headingMatch.groupValues[1].length
                val text = headingMatch.groupValues[2].trimEnd('#').trim()
                blocks.add(MarkdownBlock.Heading(level, text))
                i++
                continue
            }

            // Blockquote >
            if (trimmed.startsWith(">")) {
                val quoteLines = mutableListOf<String>()
                while (i < rawLines.size && rawLines[i].trim().startsWith(">")) {
                    quoteLines.add(rawLines[i].trim().removePrefix(">").trimStart())
                    i++
                }
                blocks.add(MarkdownBlock.Quote(quoteLines.joinToString("\n")))
                continue
            }

            // Table | a | b |
            if (trimmed.startsWith("|") && i + 1 < rawLines.size && isTableSeparator(rawLines[i + 1].trim())) {
                val headers = splitTableRow(trimmed)
                i += 2 // skip header + separator
                val rows = mutableListOf<List<String>>()
                while (i < rawLines.size && rawLines[i].trim().startsWith("|")) {
                    rows.add(splitTableRow(rawLines[i].trim()))
                    i++
                }
                blocks.add(MarkdownBlock.Table(headers, rows))
                continue
            }

            // Task list item - [x] / - [ ]
            val taskMatch = Regex("""^[-*+]\s+\[([ xX])]\s+(.*)$""").find(trimmed)
            if (taskMatch != null) {
                val checked = taskMatch.groupValues[1].equals("x", ignoreCase = true)
                blocks.add(MarkdownBlock.BulletItem(taskMatch.groupValues[2], checked = checked))
                i++
                continue
            }

            // Bullet list item
            val bulletMatch = Regex("""^[-*+]\s+(.*)$""").find(trimmed)
            if (bulletMatch != null) {
                blocks.add(MarkdownBlock.BulletItem(bulletMatch.groupValues[1], checked = null))
                i++
                continue
            }

            // Numbered list item
            val numMatch = Regex("""^(\d+)[.)]\s+(.*)$""").find(trimmed)
            if (numMatch != null) {
                blocks.add(MarkdownBlock.NumberedItem(numMatch.groupValues[1], numMatch.groupValues[2]))
                i++
                continue
            }

            // Paragraph (accumulate consecutive plain lines)
            val paraLines = mutableListOf(trimmed)
            i++
            while (i < rawLines.size) {
                val next = rawLines[i].trim()
                if (next.isEmpty() ||
                    next.startsWith("#") ||
                    next.startsWith("```") ||
                    next.startsWith(">") ||
                    next.startsWith("|") ||
                    next.matches(Regex("""^[-*+]\s+.*""")) ||
                    next.matches(Regex("""^\d+[.)]\s+.*""")) ||
                    next.matches(Regex("""^([-*_])(\s*\1){2,}$"""))
                ) {
                    break
                }
                paraLines.add(next)
                i++
            }
            blocks.add(MarkdownBlock.Paragraph(paraLines.joinToString(" ")))
        }

        return blocks
    }

    private fun isTableSeparator(line: String): Boolean {
        return line.startsWith("|") && line.replace("|", "").replace("-", "").replace(":", "").isBlank()
    }

    private fun splitTableRow(line: String): List<String> {
        return line
            .trim()
            .removePrefix("|")
            .removeSuffix("|")
            .split("|")
            .map { it.trim() }
    }
}
