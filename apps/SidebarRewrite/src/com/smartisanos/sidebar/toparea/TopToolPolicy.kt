package com.smartisanos.sidebar.toparea

internal enum class TopToolKind {
    PIN,
    RECENT,
    DICTIONARY,
}

internal data class TopToolState(
    val pinned: Boolean = false,
    val recentVisible: Boolean = false,
    val dictionaryVisible: Boolean = false,
)

internal sealed interface TopToolEffect {
    data object PinCurrentTask : TopToolEffect
    data object ShowRecentPhoto : TopToolEffect
    data object DismissContent : TopToolEffect
    data object ShowDictionary : TopToolEffect
    data object DismissDictionary : TopToolEffect
}

internal data class TopToolTransition(
    val state: TopToolState,
    val effects: List<TopToolEffect>,
)

internal object TopToolPolicy {
    fun click(state: TopToolState, tool: TopToolKind): TopToolTransition = when (tool) {
        TopToolKind.PIN -> TopToolTransition(
            state = state,
            effects = listOf(TopToolEffect.PinCurrentTask),
        )

        TopToolKind.RECENT -> if (state.recentVisible) {
            TopToolTransition(
                state = state.copy(recentVisible = false),
                effects = listOf(TopToolEffect.DismissContent),
            )
        } else {
            TopToolTransition(
                state = state.copy(recentVisible = true),
                effects = listOf(TopToolEffect.ShowRecentPhoto),
            )
        }

        TopToolKind.DICTIONARY -> if (state.dictionaryVisible) {
            TopToolTransition(
                state = state.copy(dictionaryVisible = false),
                effects = listOf(TopToolEffect.DismissDictionary),
            )
        } else {
            TopToolTransition(
                state = state.copy(dictionaryVisible = true),
                effects = listOf(TopToolEffect.ShowDictionary),
            )
        }
    }

    fun pinChanged(state: TopToolState, pinned: Boolean): TopToolState =
        state.copy(pinned = pinned)

    fun contentVisibilityChanged(state: TopToolState, visible: Boolean): TopToolState =
        state.copy(recentVisible = visible)

    fun dictionaryVisibilityChanged(state: TopToolState, visible: Boolean): TopToolState =
        state.copy(dictionaryVisible = visible)
}
