package com.smartisanos.sidebar.toparea

data class LegacyAppRow(
    val packageName: String,
    val componentName: String,
    val weight: Int,
    val userId: Int,
    val deleted: Boolean,
)

data class AppStripEntry(
    val packageName: String,
    val componentName: String,
    val weight: Int,
    val userId: Int,
)

object AppStripModel {
    fun build(rows: List<LegacyAppRow>): List<AppStripEntry> = rows
        .asSequence()
        .filterNot(LegacyAppRow::deleted)
        .sortedByDescending(LegacyAppRow::weight)
        .map { row ->
            AppStripEntry(
                packageName = row.packageName,
                componentName = row.componentName,
                weight = row.weight,
                userId = row.userId.takeIf { it == 0 || it == 10 } ?: 0,
            )
        }
        .distinctBy { Triple(it.packageName, it.componentName, it.userId) }
        .take(MAX_APPS)
        .toList()

    fun move(
        entries: List<AppStripEntry>,
        dragged: AppStripEntry,
        targetIndex: Int,
    ): List<AppStripEntry> {
        if (entries.size < 2) return entries
        val sourceIndex = entries.indexOfFirst { it.hasSameIdentity(dragged) }
        if (sourceIndex == -1) return entries
        val boundedTarget = targetIndex.coerceIn(entries.indices)
        if (sourceIndex == boundedTarget) return entries

        val reordered = entries.toMutableList().apply {
            add(boundedTarget, removeAt(sourceIndex))
        }
        return reordered.mapIndexed { index, entry ->
            entry.copy(weight = reordered.lastIndex - index)
        }
    }

    private fun AppStripEntry.hasSameIdentity(other: AppStripEntry): Boolean =
        packageName == other.packageName &&
            componentName == other.componentName &&
            userId == other.userId

    private const val MAX_APPS = 20
}
