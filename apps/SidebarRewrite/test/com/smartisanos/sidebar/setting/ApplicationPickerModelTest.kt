package com.smartisanos.sidebar.setting

import org.junit.Assert.assertEquals
import org.junit.Test

class ApplicationPickerModelTest {
    @Test
    fun normalizesLaunchersAndMarksCurrentSelection() {
        val result = ApplicationPickerModel.build(
            candidates = listOf(
                LauncherCandidate("pkg.z", "Z", "Zulu"),
                LauncherCandidate("pkg.a", "A", "Alpha"),
                LauncherCandidate("pkg.a", "A", "Alpha duplicate"),
                LauncherCandidate("com.smartisanos.sidebar", "Self", "一步"),
            ),
            selected = setOf(AppIdentity("pkg.z", "Z", 0)),
            ownPackage = "com.smartisanos.sidebar",
        )

        assertEquals(
            listOf(
                PickerApp(AppIdentity("pkg.a", "A", 0), "Alpha", false),
                PickerApp(AppIdentity("pkg.z", "Z", 0), "Zulu", true),
            ),
            result,
        )
    }

    @Test
    fun selectionLimitRejectsTheTwentyFirstAppButStillAllowsRemoval() {
        val unselected = PickerApp(AppIdentity("pkg.new", "New", 0), "New", selected = false)
        val selected = unselected.copy(selected = true)

        assertEquals(
            PickerToggleDecision.REJECT_LIMIT,
            ApplicationPickerModel.decideToggle(unselected, selectedCount = 20),
        )
        assertEquals(
            PickerToggleDecision.REMOVE,
            ApplicationPickerModel.decideToggle(selected, selectedCount = 20),
        )
    }
}
