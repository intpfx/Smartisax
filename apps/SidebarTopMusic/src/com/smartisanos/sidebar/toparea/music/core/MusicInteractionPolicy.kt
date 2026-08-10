package com.smartisanos.sidebar.toparea.music.core

object MusicPresentationMode {
    const val IMMERSIVE: Int = 0
    const val CONTROLS: Int = 1
}

data class MusicInteractionState(
    val mode: Int = MusicPresentationMode.IMMERSIVE,
    val controlsHideAtElapsedRealtimeMs: Long? = null,
    val scrubFraction: Float? = null,
)

sealed interface MusicInteractionEvent {
    data class SurfaceTapped(val elapsedRealtimeMs: Long) : MusicInteractionEvent
    data class ControlUsed(val elapsedRealtimeMs: Long) : MusicInteractionEvent
    data class ScrubStarted(val fraction: Float) : MusicInteractionEvent
    data class ScrubMoved(val fraction: Float) : MusicInteractionEvent
    data object ScrubFinished : MusicInteractionEvent
    data class Timeout(val elapsedRealtimeMs: Long) : MusicInteractionEvent
    data object Reset : MusicInteractionEvent
}

fun reduceMusicInteraction(
    state: MusicInteractionState,
    event: MusicInteractionEvent,
): MusicInteractionState = when (event) {
    is MusicInteractionEvent.SurfaceTapped -> {
        if (state.mode == MusicPresentationMode.CONTROLS) {
            MusicInteractionState()
        } else {
            state.copy(
                mode = MusicPresentationMode.CONTROLS,
                controlsHideAtElapsedRealtimeMs = event.elapsedRealtimeMs + CONTROL_VISIBILITY_MS,
            )
        }
    }
    is MusicInteractionEvent.ControlUsed -> state.copy(
        mode = MusicPresentationMode.CONTROLS,
        controlsHideAtElapsedRealtimeMs = event.elapsedRealtimeMs + CONTROL_VISIBILITY_MS,
    )
    is MusicInteractionEvent.ScrubStarted -> state.copy(scrubFraction = event.fraction.normalizedFraction())
    is MusicInteractionEvent.ScrubMoved -> {
        if (state.scrubFraction == null) state else state.copy(scrubFraction = event.fraction.normalizedFraction())
    }
    MusicInteractionEvent.ScrubFinished -> state.copy(scrubFraction = null)
    is MusicInteractionEvent.Timeout -> {
        val deadline = state.controlsHideAtElapsedRealtimeMs
        if (state.scrubFraction == null && deadline != null && event.elapsedRealtimeMs >= deadline) {
            MusicInteractionState()
        } else {
            state
        }
    }
    MusicInteractionEvent.Reset -> MusicInteractionState()
}

fun progressFraction(
    snapshot: MusicSessionSnapshot?,
    elapsedRealtimeMs: Long,
    scrubFraction: Float?,
): Float {
    if (scrubFraction != null) return scrubFraction.normalizedFraction()
    val current = snapshot ?: return 0f
    val duration = current.durationMs
    if (duration <= 0L) return 0f
    return (projectPosition(current, elapsedRealtimeMs).toFloat() / duration).normalizedFraction()
}

fun seekPositionMs(fraction: Float, durationMs: Long): Long =
    if (durationMs <= 0L) 0L else (durationMs * fraction.normalizedFraction()).toLong()

fun lyricProgressFraction(
    lines: List<TimedLyricLine>,
    lineIndex: Int?,
    positionMs: Long,
    durationMs: Long,
): Float {
    val index = lineIndex ?: return 0f
    val start = lines.getOrNull(index)?.startMs ?: return 0f
    val nextStart = lines.getOrNull(index + 1)?.startMs
    val end = when {
        nextStart != null && nextStart > start -> nextStart
        durationMs > start -> durationMs
        else -> start + DEFAULT_LYRIC_LINE_DURATION_MS
    }
    return ((positionMs - start).toFloat() / (end - start).coerceAtLeast(1L)).normalizedFraction()
}

private fun Float.normalizedFraction(): Float =
    when {
        isNaN() -> 0f
        else -> coerceIn(0f, 1f)
    }

const val CONTROL_VISIBILITY_MS: Long = 4_200L
private const val DEFAULT_LYRIC_LINE_DURATION_MS = 4_000L
