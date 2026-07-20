package com.spacebagel.mdwidget

data class MarkdownTask(
    val id: Int,
    val text: String,
    val isChecked: Boolean,
    val indentLevel: Int,
    val originalLine: String
)

object MarkdownParser {
    // Matches optional spaces, dash or asterisk, spaces, brackets with space or x, spaces, and the text
    private val taskRegex = Regex("""^(\s*)[-*]\s+\[([ xX])]\s+(.*)$""")

    fun parseTasks(content: String): List<MarkdownTask> {
        val tasks = mutableListOf<MarkdownTask>()
        val lines = content.lines()
        for ((index, line) in lines.withIndex()) {
            val match = taskRegex.matchEntire(line)
            if (match != null) {
                val indent = match.groupValues[1]
                val check = match.groupValues[2]
                val text = match.groupValues[3]
                
                val indentLevel = indent.length
                val isChecked = check.equals("x", ignoreCase = true)
                
                tasks.add(MarkdownTask(
                    id = index,
                    text = text,
                    isChecked = isChecked,
                    indentLevel = indentLevel,
                    originalLine = line
                ))
            }
        }
        return tasks
    }
    
    fun toggleTaskInContent(content: String, lineIndex: Int): String {
        val lines = content.lines().toMutableList()
        if (lineIndex in lines.indices) {
            val line = lines[lineIndex]
            val match = taskRegex.matchEntire(line)
            if (match != null) {
                val check = match.groupValues[2]
                val newCheck = if (check.equals("x", ignoreCase = true)) " " else "x"
                
                val bracketIndex = line.indexOf('[')
                if (bracketIndex != -1 && bracketIndex + 1 < line.length) {
                    val newLine = line.substring(0, bracketIndex + 1) + newCheck + line.substring(bracketIndex + 2)
                    lines[lineIndex] = newLine
                }
            }
        }
        return lines.joinToString("\n")
    }
}
