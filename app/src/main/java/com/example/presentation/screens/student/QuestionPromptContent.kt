package com.example.presentation.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.material3.Text

internal data class MarkdownQuestionTable(
    val headers: List<String>,
    val rows: List<List<String>>,
)

internal data class ParsedQuestionPrompt(
    val prose: String,
    val table: MarkdownQuestionTable?,
)

internal fun parseMarkdownQuestionPrompt(prompt: String): ParsedQuestionPrompt {
    val lines = prompt.replace("\r", "").lines()
    val separatorIndex = lines.indexOfFirst { line ->
        val cells = line.trim().trim('|').split('|').map { it.trim() }
        cells.size >= 2 && cells.all { it.matches(Regex("^:?-{3,}:?$")) }
    }
    if (separatorIndex <= 0 || separatorIndex >= lines.lastIndex) {
        return ParsedQuestionPrompt(prompt, null)
    }
    val headerLine = lines[separatorIndex - 1].trim()
    if (!headerLine.contains('|')) return ParsedQuestionPrompt(prompt, null)
    fun cells(line: String): List<String> = line.trim().trim('|').split('|').map { it.trim() }
    val headers = cells(headerLine)
    val rows = lines.drop(separatorIndex + 1)
        .takeWhile { it.contains('|') }
        .map(::cells)
        .filter { it.size == headers.size && it.any(String::isNotBlank) }
    if (headers.size < 2 || rows.isEmpty()) return ParsedQuestionPrompt(prompt, null)
    val prose = lines.take(separatorIndex - 1).joinToString("\n").trimEnd()
    return ParsedQuestionPrompt(prose, MarkdownQuestionTable(headers, rows))
}

@Composable
internal fun QuestionPromptText(
    prompt: String,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val parsed = parseMarkdownQuestionPrompt(prompt)
    Column(
        modifier = modifier.then(if (testTag == null) Modifier else Modifier.testTag(testTag)),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (parsed.prose.isNotBlank()) {
            Text(
                text = parsed.prose,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        parsed.table?.let { table ->
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("exam_question_markdown_table"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        table.headers.forEachIndexed { index, header ->
                            val isHeader = index == 0
                            TableCell(header, isHeader)
                        }
                        table.rows.forEach { row ->
                            TableCell(row.firstOrNull().orEmpty(), false)
                        }
                    }
                    table.headers.drop(1).forEachIndexed { columnIndex, _ ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TableCell(table.headers[columnIndex + 1], true)
                            table.rows.forEach { row ->
                                TableCell(row.getOrNull(columnIndex + 1).orEmpty(), false, technical = true)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableCell(text: String, header: Boolean, technical: Boolean = false) {
    CompositionLocalProvider(
        LocalLayoutDirection provides if (technical) LayoutDirection.Ltr else LayoutDirection.Rtl,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (header) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.padding(horizontal = 1.dp),
        ) {
            Text(
                text = text,
                fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            )
        }
    }
}
