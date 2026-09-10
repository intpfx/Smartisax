package com.smartisax.music.preview

enum class PreviewScreen(val key: String) {
    LIBRARY("library"),
    ALBUM("album"),
    QUEUE("queue"),
    SETTINGS("settings"),
    PLAYBACK("playback"),
    SEARCH("search"),
}

data class PreviewState(val screen: PreviewScreen = PreviewScreen.LIBRARY)

fun screenFromKey(key: String?): PreviewScreen =
    PreviewScreen.entries.firstOrNull { it.key == key?.lowercase() } ?: PreviewScreen.LIBRARY

fun movePreview(state: PreviewState, direction: Int): PreviewState {
    val screens = PreviewScreen.entries
    val offset = if (direction >= 0) 1 else -1
    val next = (state.screen.ordinal + offset + screens.size) % screens.size
    return state.copy(screen = screens[next])
}
