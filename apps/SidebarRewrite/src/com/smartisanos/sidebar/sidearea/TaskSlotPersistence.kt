package com.smartisanos.sidebar.sidearea

import android.content.Context

internal class TaskSlotPersistence(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): List<TaskSlot> = TaskSlotModel.restore(
        (0 until SLOT_COUNT).map { index ->
            PersistedTaskSlot(
                index = index,
                taskId = preferences.getInt("$TASK_ID_PREFIX$index", -1),
                rotation = preferences.getInt("$ROTATION_PREFIX$index", 0),
            )
        },
    )

    fun save(slots: List<TaskSlot>) {
        preferences.edit().apply {
            (0 until SLOT_COUNT).forEach { index ->
                remove("$TASK_ID_PREFIX$index")
                remove("$ROTATION_PREFIX$index")
            }
            slots.forEach { slot ->
                putInt("$TASK_ID_PREFIX${slot.index}", slot.taskId)
                putInt("$ROTATION_PREFIX${slot.index}", slot.rotation)
            }
        }.apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "side_widows"
        const val TASK_ID_PREFIX = "side_window_task_id_"
        const val ROTATION_PREFIX = "sidebar_window_task_rotation_"
        const val SLOT_COUNT = 3
    }
}
