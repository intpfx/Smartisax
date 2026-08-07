package com.smartisanos.sidebar.storage.db

enum class SyncTable(
    val path: String,
    val databaseName: String,
    val databaseVersion: Int,
    val uniqueColumns: List<String>,
) {
    APPS(
        path = "apps",
        databaseName = "apps",
        databaseVersion = 3,
        uniqueColumns = listOf("packagename", "componentname", "userid"),
    ),
    RESOLVE_INFO(
        path = "resolveinfo",
        databaseName = "resolveinfo",
        databaseVersion = 4,
        uniqueColumns = listOf("packagename", "names", "userid"),
    ),
}

data class SyncRoute(
    val table: SyncTable,
    val itemId: Long?,
) {
    companion object {
        fun resolve(pathSegments: List<String>): SyncRoute? {
            if (pathSegments.size !in 1..2) return null
            val table = SyncTable.entries.firstOrNull { it.path == pathSegments[0] } ?: return null
            val itemId = pathSegments.getOrNull(1)?.toLongOrNull()
            if (pathSegments.size == 2 && itemId == null) return null
            return SyncRoute(table, itemId)
        }
    }
}
