package com.smartisanos.sidebar.sidearea

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskSlotModelTest {
    @Test
    fun restoresOnlyValidDistinctSlots() {
        val slots = TaskSlotModel.restore(
            listOf(
                PersistedTaskSlot(index = 2, taskId = 30, rotation = 1),
                PersistedTaskSlot(index = 0, taskId = 10, rotation = 0),
                PersistedTaskSlot(index = 1, taskId = 10, rotation = 3),
                PersistedTaskSlot(index = 5, taskId = 50, rotation = 0),
                PersistedTaskSlot(index = 1, taskId = -1, rotation = 0),
            ),
        )

        assertEquals(
            listOf(
                TaskSlot(index = 0, taskId = 10, rotation = 0),
                TaskSlot(index = 2, taskId = 30, rotation = 1),
            ),
            slots,
        )
    }

    @Test
    fun insertsIntoFirstFreeSlotAndMovesDuplicates() {
        val initial = listOf(
            TaskSlot(index = 0, taskId = 10, rotation = 0),
            TaskSlot(index = 2, taskId = 30, rotation = 0),
        )

        assertEquals(
            listOf(
                TaskSlot(index = 0, taskId = 10, rotation = 0),
                TaskSlot(index = 1, taskId = 20, rotation = 1),
                TaskSlot(index = 2, taskId = 30, rotation = 0),
            ),
            TaskSlotModel.insert(initial, taskId = 20, rotation = 1),
        )
        assertEquals(
            listOf(
                TaskSlot(index = 0, taskId = 10, rotation = 0),
                TaskSlot(index = 1, taskId = 20, rotation = 2),
                TaskSlot(index = 2, taskId = 30, rotation = 0),
            ),
            TaskSlotModel.insert(initial, taskId = 20, rotation = 2, preferredIndex = 1),
        )
        assertEquals(
            listOf(
                TaskSlot(index = 0, taskId = 10, rotation = 0),
                TaskSlot(index = 1, taskId = 30, rotation = 3),
            ),
            TaskSlotModel.insert(initial, taskId = 30, rotation = 3, preferredIndex = 1),
        )
    }
}
