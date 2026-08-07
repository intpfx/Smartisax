package com.smartisanos.sidebar.toparea

import android.content.ContentProviderOperation
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import com.smartisanos.sidebar.storage.db.SidebarSyncProvider

internal class LegacyAppRepository(private val context: Context) {
    fun load(): List<AppStripEntry> {
        val rows = context.contentResolver.query(
            APPS_URI,
            arrayOf("packagename", "componentname", "weight", "userid", "deleted"),
            null,
            null,
            null,
        )?.use { cursor ->
            val packageIndex = cursor.getColumnIndexOrThrow("packagename")
            val componentIndex = cursor.getColumnIndexOrThrow("componentname")
            val weightIndex = cursor.getColumnIndexOrThrow("weight")
            val userIndex = cursor.getColumnIndexOrThrow("userid")
            val deletedIndex = cursor.getColumnIndexOrThrow("deleted")
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        LegacyAppRow(
                            packageName = cursor.getString(packageIndex),
                            componentName = cursor.getString(componentIndex),
                            weight = cursor.getInt(weightIndex),
                            userId = cursor.getInt(userIndex),
                            deleted = cursor.getInt(deletedIndex) == 1,
                        ),
                    )
                }
            }
        }.orEmpty()
        return AppStripModel.build(rows)
    }

    fun saveOrder(entries: List<AppStripEntry>): Boolean {
        if (entries.isEmpty()) return true
        val operations = ArrayList(entries.map { entry ->
            ContentProviderOperation.newUpdate(APPS_URI)
                .withValues(ContentValues().apply { put("weight", entry.weight) })
                .withSelection(
                    "packagename=? AND componentname=? AND userid=? AND deleted=0",
                    arrayOf(
                        entry.packageName,
                        entry.componentName,
                        entry.userId.toString(),
                    ),
                )
                .build()
        })
        val results = context.contentResolver.applyBatch(SidebarSyncProvider.AUTHORITY, operations)
        return results.size == operations.size && results.all { it.count == 1 }
    }

    companion object {
        val APPS_URI: Uri = Uri.parse("content://com.smartisanos.sidebar.sync/apps")
    }
}
