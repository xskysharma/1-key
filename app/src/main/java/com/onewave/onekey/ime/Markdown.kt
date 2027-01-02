package com.onewave.onekey.ime

/** Plain Markdown, not an emulation of the host app's rich text APIs. */
internal enum class Markdown(val label: String, val glyph: String) {
    BOLD("Bold", "B"), ITALIC("Italic", "I"), STRIKE("Strike", "S"),
    HEADING("Heading", "H"), BULLET("Bullet list", "•"), NUMBERED("Numbered list", "1."),
    TASK("Checklist", "☑"), QUOTE("Block quote", "❯"), CODE("Inline code", "`"),
    BLOCK("Code block", "{ }"), LINK("Link", "↗"), TABLE("Table", "▦");

    data class Edit(val before: String, val after: String = "")

    fun format(selection: String, chat: Boolean = false): Edit {
        fun wrap(left: String, right: String) =
            if (selection.isEmpty()) Edit(left, right) else Edit(left + selection + right)
        fun lines(prefix: (Int) -> String) =
            Edit(selection.split('\n').mapIndexed { i, line -> prefix(i) + line }.joinToString("\n"))
        return when (this) {
            BOLD -> if (chat) wrap("*", "*") else wrap("**", "**")
            ITALIC -> wrap("_", "_")
            STRIKE -> if (chat) wrap("~", "~") else wrap("~~", "~~")
            HEADING -> lines { "## " }
            BULLET -> lines { "- " }
            NUMBERED -> lines { "${it + 1}. " }
            TASK -> lines { "- [ ] " }
            QUOTE -> lines { "> " }
            CODE -> {
                val fence = "`".repeat((Regex("`+").findAll(selection).maxOfOrNull { it.value.length } ?: 0) + 1)
                if (selection.startsWith(96.toChar()) || selection.endsWith(96.toChar())) wrap("$fence ", " $fence")
                else wrap(fence, fence)
            }
            BLOCK -> {
                val fence = "`".repeat(maxOf(3, (Regex("`+").findAll(selection).maxOfOrNull { it.value.length } ?: 0) + 1))
                wrap("$fence\n", "\n$fence")
            }
            LINK -> if (selection.isEmpty()) Edit("[", "](https://)") else if (Regex("""https?://\S+""").matches(selection))
                Edit("[", "](<" + selection.replace(">", "%3E") + ">)")
                else Edit("[" + selection.replace("]", "\\]") + "](", ")")
            TABLE -> if (selection.isEmpty()) Edit("| Before | After |\n| --- | --- |\n| ", " |  |")
                else Edit("| Before | After |\n| --- | --- |\n" + selection.lines().joinToString("\n") { "| ${it.replace("|", "\\|")} |  |" })
        }
    }
}
