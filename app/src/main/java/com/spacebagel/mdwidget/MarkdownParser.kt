package com.spacebagel.mdwidget

data class MarkdownTask(
    val id: Int,
    val text: String,
    val isChecked: Boolean,
    val indentLevel: Int,
    val originalLine: String
)

sealed class MarkdownItem {
    data class Task(val task: MarkdownTask) : MarkdownItem()
    data class Header(val id: Int, val level: Int, val text: String) : MarkdownItem()
}

object MarkdownParser {
    // Matches optional spaces, dash or asterisk, spaces, brackets with space or x, spaces, and the text
    private val taskRegex = Regex("""^(\s*)[-*]\s+\[([ xX])]\s+(.*)$""")
    // Matches headers: optional spaces, 1-6 hashes, spaces, and text
    private val headerRegex = Regex("""^(\s*)(#{1,6})\s+(.*)$""")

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

    fun parseItems(content: String): List<MarkdownItem> {
        val items = mutableListOf<MarkdownItem>()
        val lines = content.lines()
        for ((index, line) in lines.withIndex()) {
            val taskMatch = taskRegex.matchEntire(line)
            if (taskMatch != null) {
                val indent = taskMatch.groupValues[1]
                val check = taskMatch.groupValues[2]
                val text = taskMatch.groupValues[3]
                
                val indentLevel = indent.length
                val isChecked = check.equals("x", ignoreCase = true)
                
                items.add(MarkdownItem.Task(MarkdownTask(
                    id = index,
                    text = text,
                    isChecked = isChecked,
                    indentLevel = indentLevel,
                    originalLine = line
                )))
            } else {
                val headerMatch = headerRegex.matchEntire(line)
                if (headerMatch != null) {
                    val hashes = headerMatch.groupValues[2]
                    val text = headerMatch.groupValues[3]
                    items.add(MarkdownItem.Header(
                        id = index,
                        level = hashes.length,
                        text = text
                    ))
                }
            }
        }
        return items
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

    fun editTaskInContent(content: String, lineIndex: Int, newText: String): String {
        val lines = content.lines().toMutableList()
        if (lineIndex in lines.indices) {
            val line = lines[lineIndex]
            val match = taskRegex.matchEntire(line)
            if (match != null) {
                val indent = match.groupValues[1]
                val check = match.groupValues[2]
                lines[lineIndex] = "${indent}- [${check}] ${newText.trim()}"
            }
        }
        return lines.joinToString("\n")
    }

    fun deleteTaskInContent(content: String, lineIndex: Int): String {
        val lines = content.lines().toMutableList()
        if (lineIndex in lines.indices) {
            lines.removeAt(lineIndex)
        }
        return lines.joinToString("\n")
    }

    fun addTaskToContent(content: String, taskText: String): String {
        val trimmedTask = taskText.trim()
        if (trimmedTask.isEmpty()) return content
        val newTaskLine = "- [ ] $trimmedTask"
        if (content.isEmpty()) {
            return newTaskLine
        }
        return if (content.endsWith("\n")) {
            "$content$newTaskLine"
        } else {
            "$content\n$newTaskLine"
        }
    }
}
