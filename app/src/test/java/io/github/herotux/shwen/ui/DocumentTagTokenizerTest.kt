package io.github.herotux.shwen.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentTagTokenizerTest {
    @Test
    fun commitsWordWhenSpaceIsTyped() {
        assertEquals(
            TagInputResult(listOf("passport"), ""),
            DocumentTagTokenizer.consume("passport ", emptyList())
        )
    }

    @Test
    fun commitsCompletedWordsAndKeepsCurrentWord() {
        assertEquals(
            TagInputResult(listOf("car"), "insur"),
            DocumentTagTokenizer.consume("car insur", emptyList())
        )
    }

    @Test
    fun supportsPersianCommaAndHashtagPrefix() {
        assertEquals(
            TagInputResult(listOf("مالی", "مهم"), ""),
            DocumentTagTokenizer.consume("#مالی، #مهم،", emptyList())
        )
    }

    @Test
    fun ignoresExistingAndRepeatedTagsCaseInsensitively() {
        assertEquals(
            TagInputResult(listOf("new"), ""),
            DocumentTagTokenizer.consume("EXISTING new NEW ", listOf("existing"))
        )
    }

    @Test
    fun leavesInputUntouchedUntilASeparatorAppears() {
        assertEquals(
            TagInputResult(emptyList(), "important-tag"),
            DocumentTagTokenizer.consume("important-tag", emptyList())
        )
    }
}
