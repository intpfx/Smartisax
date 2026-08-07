package com.smartisanos.sidebar.sidearea

data class PersistedTaskSlot(
    val index: Int,
    val taskId: Int,
    val rotation: Int,
)

data class TaskSlot(
    val index: Int,
    val taskId: Int,
    val rotation: Int,
)

object TaskSlotModel {
    fun restore(rows: List<PersistedTaskSlot>): List<TaskSlot> = rows
        .asSequence()
        .filter { it.index in SLOT_RANGE && it.taskId > 0 }
        .sortedBy(PersistedTaskSlot::index)
        .distinctBy(PersistedTaskSlot::taskId)
        .map { TaskSlot(it.index, it.taskId, it.rotation.normalizeRotation()) }
        .toList()

    fun insert(
        current: List<TaskSlot>,
        taskId: Int,
        rotation: Int,
        preferredIndex: Int? = null,
    ): List<TaskSlot> {
        if (taskId <= 0) return current
        val withoutDuplicate = current.filterNot { it.taskId == taskId }
        val index = preferredIndex
            ?.takeIf { it in SLOT_RANGE }
            ?: SLOT_RANGE.firstOrNull { candidate -> withoutDuplicate.none { it.index == candidate } }
            ?: SLOT_RANGE.last
        return withoutDuplicate
            .filterNot { it.index == index }
            .plus(TaskSlot(index, taskId, rotation.normalizeRotation()))
            .sortedBy(TaskSlot::index)
    }

    fun remove(current: List<TaskSlot>, index: Int): List<TaskSlot> =
        current.filterNot { it.index == index }

    private fun Int.normalizeRotation(): Int = takeIf { it in 0..3 } ?: 0

    private val SLOT_RANGE = 0 until 3
}
