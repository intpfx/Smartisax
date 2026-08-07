package com.smartisanos.sidebar.dictionary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DictionaryResultPolicyTest {
    @Test
    fun validSelectionBecomesAPopupRequestWithoutAndroidObjects() {
        val request = DictionaryResultPolicy.popupFor(
            DictionarySelection(
                valid = true,
                text = "  Kotlin  ",
                left = 100,
                top = 300,
                right = 280,
                bottom = 360,
                displayId = 0,
            ),
        )

        assertEquals(
            DictionaryPopupRequest(
                text = "Kotlin",
                left = 100,
                top = 300,
                right = 280,
                bottom = 360,
                displayId = 0,
            ),
            request,
        )
    }

    @Test
    fun invalidOrBlankSelectionsNeverCreateAWindow() {
        assertNull(
            DictionaryResultPolicy.popupFor(
                DictionarySelection(false, "Kotlin", 0, 0, 1, 1, 0),
            ),
        )
        assertNull(
            DictionaryResultPolicy.popupFor(
                DictionarySelection(true, "  ", 0, 0, 1, 1, 0),
            ),
        )
    }
}
