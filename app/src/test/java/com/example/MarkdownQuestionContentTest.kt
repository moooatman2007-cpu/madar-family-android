package com.example

import com.example.presentation.screens.student.parseMarkdownQuestionPrompt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MarkdownQuestionContentTest {
    @Test
    fun parsesArabicPromptAndTechnicalCellsWithoutChangingProse() {
        val parsed = parseMarkdownQuestionPrompt(
            "هل يقع الجهازان في الشبكة الفرعية نفسها؟\n\n| الجهاز | عنوان IPv4 | قناع الشبكة |\n| --- | --- | --- |\n| PC-A | 192.168.1.10 | 255.255.255.0 |\n| PC-B | 192.168.1.20 | 255.255.255.0 |",
        )
        assertEquals("هل يقع الجهازان في الشبكة الفرعية نفسها؟", parsed.prose)
        val table = assertNotNull(parsed.table)
        assertEquals(listOf("الجهاز", "عنوان IPv4", "قناع الشبكة"), table.headers)
        assertEquals("192.168.1.20", table.rows[1][1])
    }

    @Test
    fun leavesLegacyPlainPromptUntouched() {
        val prompt = "سؤال عادي بلا جدول أو HTML"
        val parsed = parseMarkdownQuestionPrompt(prompt)
        assertEquals(prompt, parsed.prose)
        assertNull(parsed.table)
    }
}
