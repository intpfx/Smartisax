package com.smartisax.music.preview

import org.junit.Assert.assertEquals
import org.junit.Test

class PreviewModelTest {
    @Test
    fun screenExtraFallsBackToLibrary() {
        assertEquals(PreviewScreen.LIBRARY, screenFromKey(null))
        assertEquals(PreviewScreen.LIBRARY, screenFromKey("unknown"))
    }

    @Test
    fun screenExtraIsCaseInsensitive() {
        assertEquals(PreviewScreen.QUEUE, screenFromKey("QUEUE"))
        assertEquals(PreviewScreen.SETTINGS, screenFromKey("settings"))
    }

    @Test
    fun navigationWrapsInBothDirections() {
        assertEquals(
            PreviewScreen.LIBRARY,
            movePreview(PreviewState(PreviewScreen.SEARCH), 1).screen,
        )
        assertEquals(
            PreviewScreen.SEARCH,
            movePreview(PreviewState(PreviewScreen.LIBRARY), -1).screen,
        )
    }
}
