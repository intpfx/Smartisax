package com.smartisanos.sidebar.toparea.music.core

import kotlin.math.max
import kotlin.math.roundToInt

data class AudioFileCandidate(
    val path: String,
    val title: String,
    val artist: String,
    val album: String,
)

fun selectPrimarySession(sessions: List<MusicSessionSnapshot>): MusicSessionSnapshot? =
    sessions
        .asSequence()
        .filter { snapshot -> snapshot.hasMetadata }
        .sortedWith(
            compareByDescending<MusicSessionSnapshot> { it.isPlaying }
                .thenByDescending { it.capabilities.canPlayPause }
                .thenByDescending { it.lastActivityElapsedRealtimeMs }
                .thenBy { it.packageName }
                .thenBy { it.sourceId },
        )
        .firstOrNull()

fun mergeCompatibleSession(
    primary: MusicSessionSnapshot,
    fallback: MusicSessionSnapshot?,
): MusicSessionSnapshot {
    if (fallback == null || !sameTrack(primary, fallback)) return primary
    val timing = if (fallback.lastActivityElapsedRealtimeMs >= primary.lastActivityElapsedRealtimeMs) {
        fallback
    } else {
        primary
    }
    return primary.copy(
        title = primary.title.ifBlank { fallback.title },
        artist = primary.artist.ifBlank { fallback.artist },
        album = primary.album.ifBlank { fallback.album },
        durationMs = fallback.durationMs.takeIf { it > 0L } ?: primary.durationMs,
        positionMs = timing.positionMs,
        updatedElapsedRealtimeMs = timing.updatedElapsedRealtimeMs,
        lastActivityElapsedRealtimeMs = max(
            primary.lastActivityElapsedRealtimeMs,
            fallback.lastActivityElapsedRealtimeMs,
        ),
        isPlaying = timing.isPlaying,
        capabilities = MusicCapabilities(
            canPrevious = primary.capabilities.canPrevious || fallback.capabilities.canPrevious,
            canPlayPause = primary.capabilities.canPlayPause || fallback.capabilities.canPlayPause,
            canNext = primary.capabilities.canNext || fallback.capabilities.canNext,
            canSeek = primary.capabilities.canSeek || fallback.capabilities.canSeek,
        ),
    )
}

fun selectBestAudioPath(
    snapshot: MusicSessionSnapshot,
    candidates: List<AudioFileCandidate>,
): String? = candidates
    .asSequence()
    .map { candidate -> candidate to audioCandidateScore(snapshot, candidate) }
    .filter { (_, score) -> score >= TITLE_MATCH_SCORE }
    .sortedWith(compareByDescending<Pair<AudioFileCandidate, Int>> { it.second }.thenBy { it.first.path })
    .firstOrNull()
    ?.first
    ?.path

private fun sameTrack(first: MusicSessionSnapshot, second: MusicSessionSnapshot): Boolean =
    first.packageName == second.packageName &&
        normalizedMetadata(first.title) == normalizedMetadata(second.title) &&
        normalizedMetadata(first.artist) == normalizedMetadata(second.artist)

private fun audioCandidateScore(snapshot: MusicSessionSnapshot, candidate: AudioFileCandidate): Int {
    if (normalizedMetadata(snapshot.title) != normalizedMetadata(candidate.title)) return 0
    var score = TITLE_MATCH_SCORE
    if (normalizedMetadata(snapshot.artist) == normalizedMetadata(candidate.artist)) score += 4
    if (snapshot.album.isNotBlank() && normalizedMetadata(snapshot.album) == normalizedMetadata(candidate.album)) {
        score += 2
    }
    return score
}

private fun normalizedMetadata(value: String): String {
    val normalized = StringBuilder(value.length)
    value.forEach { character ->
        if (character.isLetterOrDigit()) normalized.append(Character.toLowerCase(character))
    }
    return normalized.toString()
}

private const val TITLE_MATCH_SCORE = 8

fun projectPosition(snapshot: MusicSessionSnapshot, elapsedRealtimeMs: Long): Long {
    val elapsed = if (snapshot.isPlaying) {
        max(0L, elapsedRealtimeMs - snapshot.updatedElapsedRealtimeMs)
    } else {
        0L
    }
    val projected = max(0L, snapshot.positionMs + elapsed)
    return if (snapshot.durationMs > 0L) projected.coerceAtMost(snapshot.durationMs) else projected
}

fun selectLyricLine(lines: List<TimedLyricLine>, positionMs: Long): Int? {
    if (lines.isEmpty() || positionMs < lines.first().startMs) return null
    var low = 0
    var high = lines.lastIndex
    while (low <= high) {
        val middle = (low + high).ushr(1)
        if (lines[middle].startMs <= positionMs) {
            low = middle + 1
        } else {
            high = middle - 1
        }
    }
    return high.takeIf { it >= 0 }
}

fun fitSingleLineTextSizePx(
    measuredWidthAtMaxPx: Float,
    maxTextSizePx: Float,
    minTextSizePx: Float,
    availableWidthPx: Float,
): Float {
    require(maxTextSizePx > 0f)
    require(minTextSizePx in 0f..maxTextSizePx)
    require(availableWidthPx > 0f)
    if (measuredWidthAtMaxPx <= 0f || measuredWidthAtMaxPx <= availableWidthPx) {
        return maxTextSizePx
    }
    return (maxTextSizePx * availableWidthPx / measuredWidthAtMaxPx)
        .coerceIn(minTextSizePx, maxTextSizePx)
}

data class IntRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top

    fun contains(x: Float, y: Float): Boolean =
        x >= left && x < right && y >= top && y < bottom
}

data class MusicLayout(
    val bounds: IntRect,
    val punchCoreCenterX: Int,
    val punchCoreCenterY: Int,
    val punchCoreRadius: Int,
    val punchFadeRadius: Int,
    val previousLyricX: Int,
    val previousLyricBaseline: Int,
    val previousLyricMaxWidth: Int,
    val currentLyricX: Int,
    val currentLyricFirstBaseline: Int,
    val currentLyricSecondX: Int,
    val currentLyricSecondBaseline: Int,
    val currentLyricMaxWidth: Int,
    val nextLyricX: Int,
    val nextLyricBaseline: Int,
    val nextLyricMaxWidth: Int,
    val immersiveMetadataX: Int,
    val immersiveMetadataBaseline: Int,
    val immersiveMetadataMaxWidth: Int,
    val controlMetadataX: Int,
    val controlTitleBaseline: Int,
    val controlArtistBaseline: Int,
    val controlMetadataMaxWidth: Int,
    val controlTimeRight: Int,
    val controlTimeBaseline: Int,
    val previousControl: IntRect,
    val playPauseControl: IntRect,
    val nextControl: IntRect,
    val progressTrack: IntRect,
    val progressTouchBounds: IntRect,
)

fun planMusicLayout(widthPx: Int, heightPx: Int, density: Float): MusicLayout {
    require(widthPx > 0 && heightPx > 0)
    require(density > 0f)

    fun sx(referencePx: Int): Int = (referencePx * widthPx / 1080f).roundToInt()
    fun sy(referencePx: Int): Int = (referencePx * heightPx / 437f).roundToInt()
    fun control(centerX: Int, diameterDp: Float): IntRect {
        val half = max((diameterDp * density / 2f).roundToInt(), sx(diameterDp.roundToInt()) / 2)
        val centerY = sy(210)
        return IntRect(centerX - half, centerY - half, centerX + half, centerY + half)
    }

    val progressStyle = sidebarProgressVisualStyle()
    val progressHeight = max((progressStyle.trackHeightDp * density).roundToInt(), sy(8))
    val progressTouchHeight = max((progressStyle.touchHeightDp * density).roundToInt(), sy(28))

    return MusicLayout(
        bounds = IntRect(0, 0, widthPx, heightPx),
        punchCoreCenterX = sx(18),
        punchCoreCenterY = sy(-10),
        punchCoreRadius = sx(116),
        punchFadeRadius = sx(252),
        previousLyricX = sx(240),
        previousLyricBaseline = sy(112),
        previousLyricMaxWidth = sx(804),
        currentLyricX = sx(62),
        currentLyricFirstBaseline = sy(225),
        currentLyricSecondX = sx(62),
        currentLyricSecondBaseline = sy(225),
        currentLyricMaxWidth = sx(982),
        nextLyricX = sx(62),
        nextLyricBaseline = sy(292),
        nextLyricMaxWidth = sx(640),
        immersiveMetadataX = sx(60),
        immersiveMetadataBaseline = sy(407),
        immersiveMetadataMaxWidth = sx(640),
        controlMetadataX = sx(60),
        controlTitleBaseline = sy(350),
        controlArtistBaseline = sy(394),
        controlMetadataMaxWidth = sx(560),
        controlTimeRight = widthPx - sx(60),
        controlTimeBaseline = sy(394),
        previousControl = control(sx(310), 64f),
        playPauseControl = control(sx(540), 80f),
        nextControl = control(sx(770), 64f),
        progressTrack = IntRect(0, heightPx - progressHeight, widthPx, heightPx),
        progressTouchBounds = IntRect(0, heightPx - progressTouchHeight, widthPx, heightPx),
    )
}
