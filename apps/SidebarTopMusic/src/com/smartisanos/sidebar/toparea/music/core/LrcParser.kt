package com.smartisanos.sidebar.toparea.music.core

private val timestampPattern = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]")
private val offsetPattern = Regex("^\\[offset:([+-]?\\d+)]$", RegexOption.IGNORE_CASE)

fun parseLrc(input: String): List<TimedLyricLine> {
    var offsetMs = 0L
    val parsed = ArrayList<TimedLyricLine>()

    input.lineSequence().forEach { rawLine ->
        val line = rawLine.trim().removePrefix("\uFEFF")
        offsetPattern.matchEntire(line)?.let { match ->
            offsetMs = match.groupValues[1].toLongOrNull() ?: 0L
            return@forEach
        }

        val matches = timestampPattern.findAll(line).toList()
        if (matches.isEmpty()) return@forEach
        val text = line.substring(matches.last().range.last + 1).trim()
        if (text.isEmpty()) return@forEach
        matches.forEach { match ->
            val minute = match.groupValues[1].toLong()
            val second = match.groupValues[2].toLong()
            val fraction = match.groupValues[3]
            val fractionMs = when (fraction.length) {
                0 -> 0L
                1 -> fraction.toLong() * 100L
                2 -> fraction.toLong() * 10L
                else -> fraction.take(3).toLong()
            }
            parsed += TimedLyricLine(
                startMs = (minute * 60_000L + second * 1_000L + fractionMs + offsetMs).coerceAtLeast(0L),
                text = text,
            )
        }
    }

    return parsed
        .sortedWith(compareBy<TimedLyricLine> { it.startMs }.thenBy { it.text })
        .distinctBy { it.startMs to it.text }
}
