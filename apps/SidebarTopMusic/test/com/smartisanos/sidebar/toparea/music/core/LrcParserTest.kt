package com.smartisanos.sidebar.toparea.music.core

import org.junit.Assert.assertEquals
import org.junit.Test

class LrcParserTest {
    @Test
    fun parsesMultipleTimestampsFractionsBomAndOffset() {
        val lines = parseLrc(
            """
            ﻿[offset:+100]
            [00:01.2][00:02.34]风从很远的地方吹来
            [00:03.456]也把我们的故事轻轻翻开
            """.trimIndent(),
        )
        assertEquals(
            listOf(
                TimedLyricLine(1_300L, "风从很远的地方吹来"),
                TimedLyricLine(2_440L, "风从很远的地方吹来"),
                TimedLyricLine(3_556L, "也把我们的故事轻轻翻开"),
            ),
            lines,
        )
    }

    @Test
    fun metadataEmptyTextAndDuplicateTimestampTextAreIgnored() {
        val lines = parseLrc(
            """
            [ar:房东的猫]
            [00:01.00]
            [00:02.00]去见你
            [00:02.00]去见你
            """.trimIndent(),
        )
        assertEquals(listOf(TimedLyricLine(2_000L, "去见你")), lines)
    }

    @Test
    fun negativeOffsetClampsAtZero() {
        val lines = parseLrc("[offset:-2000]\n[00:01.00]开场")
        assertEquals(listOf(TimedLyricLine(0L, "开场")), lines)
    }
}
