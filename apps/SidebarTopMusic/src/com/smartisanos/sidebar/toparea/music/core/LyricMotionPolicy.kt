package com.smartisanos.sidebar.toparea.music.core

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

data class LyricLineMotion(
    val index: Int,
    val role: Float,
    val emphasis: Float,
    val visibility: Float,
)

data class LyricMotionFrame(
    val centerIndex: Float,
    val firstLineIndex: Int,
    val lastLineIndex: Int,
)

fun lyricMotionCenterIndex(lines: List<TimedLyricLine>, positionMs: Long): Float? {
    val activeIndex = selectLyricLine(lines, positionMs) ?: return null
    val activeBoundary = lines[activeIndex].startMs
    if (activeIndex > 0 && positionMs < activeBoundary + LYRIC_TRANSITION_POST_ROLL_MS) {
        return activeIndex - 1 + lyricBoundaryProgress(positionMs, activeBoundary)
    }

    val nextIndex = activeIndex + 1
    val nextBoundary = lines.getOrNull(nextIndex)?.startMs
    if (nextBoundary != null && positionMs >= nextBoundary - LYRIC_TRANSITION_PRE_ROLL_MS) {
        return activeIndex + lyricBoundaryProgress(positionMs, nextBoundary)
    }

    return activeIndex.toFloat()
}

fun planLyricMotion(
    lines: List<TimedLyricLine>,
    positionMs: Long,
    animateTransitions: Boolean = true,
): LyricMotionFrame? {
    val centerIndex = if (animateTransitions) {
        lyricMotionCenterIndex(lines, positionMs)
    } else {
        selectLyricLine(lines, positionMs)?.toFloat()
    } ?: return null
    val firstIndex = (floor(centerIndex).toInt() - 1).coerceAtLeast(0)
    val lastIndex = (ceil(centerIndex).toInt() + 1).coerceAtMost(lines.lastIndex)
    return LyricMotionFrame(centerIndex, firstIndex, lastIndex)
}

fun lyricLineMotion(index: Int, centerIndex: Float): LyricLineMotion {
    val role = index - centerIndex
    val distance = abs(role)
    val emphasis = (1f - distance).coerceIn(0f, 1f)
    val visibility = when {
        distance <= 1f -> SURROUNDING_VISIBILITY + (1f - SURROUNDING_VISIBILITY) * emphasis
        distance < 2f -> SURROUNDING_VISIBILITY * (2f - distance)
        else -> 0f
    }
    return LyricLineMotion(
        index = index,
        role = role,
        emphasis = emphasis,
        visibility = visibility,
    )
}

private fun lyricBoundaryProgress(positionMs: Long, boundaryMs: Long): Float {
    val linear = (
        (positionMs - (boundaryMs - LYRIC_TRANSITION_PRE_ROLL_MS)).toFloat() /
            LYRIC_TRANSITION_DURATION_MS
        ).coerceIn(0f, 1f)
    return linear * linear * (3f - 2f * linear)
}

const val LYRIC_TRANSITION_PRE_ROLL_MS: Long = 260L
const val LYRIC_TRANSITION_POST_ROLL_MS: Long = 260L
private const val LYRIC_TRANSITION_DURATION_MS: Float =
    (LYRIC_TRANSITION_PRE_ROLL_MS + LYRIC_TRANSITION_POST_ROLL_MS).toFloat()
private const val SURROUNDING_VISIBILITY = 0.58f
