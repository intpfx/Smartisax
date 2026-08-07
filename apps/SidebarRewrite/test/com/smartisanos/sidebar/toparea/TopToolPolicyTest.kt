package com.smartisanos.sidebar.toparea

import org.junit.Assert.assertEquals
import org.junit.Test

class TopToolPolicyTest {
    @Test
    fun pinAlwaysCallsTheRetainedKeyguardProvider() {
        val transition = TopToolPolicy.click(TopToolState(), TopToolKind.PIN)

        assertEquals(TopToolState(), transition.state)
        assertEquals(listOf(TopToolEffect.PinCurrentTask), transition.effects)
    }

    @Test
    fun recentToolOpensPhotoByDefaultThenDismissesTheBoard() {
        val opened = TopToolPolicy.click(TopToolState(), TopToolKind.RECENT)
        assertEquals(
            TopToolState(recentVisible = true),
            opened.state,
        )
        assertEquals(listOf(TopToolEffect.ShowRecentPhoto), opened.effects)

        val closed = TopToolPolicy.click(opened.state, TopToolKind.RECENT)
        assertEquals(TopToolState(), closed.state)
        assertEquals(listOf(TopToolEffect.DismissContent), closed.effects)
    }

    @Test
    fun dictionaryToolTogglesTheFrameworkFooDisplay() {
        val shown = TopToolPolicy.click(TopToolState(), TopToolKind.DICTIONARY)
        assertEquals(
            TopToolState(dictionaryVisible = true),
            shown.state,
        )
        assertEquals(listOf(TopToolEffect.ShowDictionary), shown.effects)

        val dismissed = TopToolPolicy.click(shown.state, TopToolKind.DICTIONARY)
        assertEquals(TopToolState(), dismissed.state)
        assertEquals(listOf(TopToolEffect.DismissDictionary), dismissed.effects)
    }

    @Test
    fun externalStateSignalsKeepTheIconsHonest() {
        val initial = TopToolState(
            pinned = true,
            recentVisible = true,
            dictionaryVisible = true,
        )

        assertEquals(
            TopToolState(pinned = false, recentVisible = true, dictionaryVisible = true),
            TopToolPolicy.pinChanged(initial, pinned = false),
        )
        assertEquals(
            TopToolState(pinned = true, recentVisible = false, dictionaryVisible = true),
            TopToolPolicy.contentVisibilityChanged(initial, visible = false),
        )
        assertEquals(
            TopToolState(pinned = true, recentVisible = true, dictionaryVisible = false),
            TopToolPolicy.dictionaryVisibilityChanged(initial, visible = false),
        )
    }
}
