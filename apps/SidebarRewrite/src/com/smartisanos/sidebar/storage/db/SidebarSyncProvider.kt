package com.smartisanos.sidebar.storage.db

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Bundle

class SidebarSyncProvider : ContentProvider() {
    private val helpers = mutableMapOf<SyncTable, SidebarTableDatabase>()

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? = when (method) {
        METHOD_INITIALIZE -> {
            SyncTable.entries.forEach { helper(it).writableDatabase }
            null
        }

        METHOD_APPS_RECOVERY,
        METHOD_RESOLVE_RECOVERY,
        -> Bundle().apply { putBoolean(method, false) }

        else -> null
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        val route = requireRoute(uri)
        val (where, args) = withItemId(route, selection, selectionArgs)
        return readable(route).query(
            route.table.path,
            projection,
            where,
            args,
            null,
            null,
            sortOrder,
        ).apply {
            setNotificationUri(requireNotNull(context).contentResolver, tableUri(route.table))
        }
    }

    override fun getType(uri: Uri): String {
        val route = requireRoute(uri)
        val kind = if (route.itemId == null) "dir" else "item"
        return "vnd.android.cursor.$kind/${route.table.path}"
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        val route = requireRoute(uri)
        val mutableValues = ContentValues(values ?: ContentValues())
        route.itemId?.let { mutableValues.put("_id", it) }
        markDirtyUnlessSyncAdapter(uri, mutableValues)

        val database = writable(route)
        val existingId = findExistingId(database, route.table, mutableValues)
        val rowId = if (existingId == null) {
            database.insert(route.table.path, null, mutableValues)
        } else {
            mutableValues.put("deleted", 0)
            database.update(
                route.table.path,
                mutableValues,
                "_id=?",
                arrayOf(existingId.toString()),
            )
            existingId
        }
        if (rowId < 0) return null
        notifyChanged(route.table)
        return tableUri(route.table).buildUpon().appendPath(rowId.toString()).build()
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        val values = ContentValues().apply { put("deleted", 1) }
        if (isSyncAdapter(uri)) values.put("dirty", 0)
        return update(uri, values, selection, selectionArgs)
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int {
        val route = requireRoute(uri)
        val mutableValues = ContentValues(values ?: ContentValues())
        markDirtyUnlessSyncAdapter(uri, mutableValues)
        val (where, args) = withItemId(route, selection, selectionArgs)
        val count = writable(route).update(route.table.path, mutableValues, where, args)
        if (count > 0) notifyChanged(route.table)
        return count
    }

    private fun helper(table: SyncTable): SidebarTableDatabase = helpers.getOrPut(table) {
        SidebarTableDatabase(requireNotNull(context), table)
    }

    private fun readable(route: SyncRoute): SQLiteDatabase = helper(route.table).readableDatabase

    private fun writable(route: SyncRoute): SQLiteDatabase = helper(route.table).writableDatabase

    private fun requireRoute(uri: Uri): SyncRoute = requireNotNull(SyncRoute.resolve(uri.pathSegments)) {
        "Unknown URI: $uri"
    }

    private fun withItemId(
        route: SyncRoute,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Pair<String?, Array<out String>?> {
        val itemId = route.itemId ?: return selection to selectionArgs
        val where = if (selection.isNullOrBlank()) "_id=?" else "_id=? AND ($selection)"
        return where to arrayOf(itemId.toString(), *(selectionArgs ?: emptyArray()))
    }

    private fun findExistingId(
        database: SQLiteDatabase,
        table: SyncTable,
        values: ContentValues,
    ): Long? {
        val explicit = values.getAsLong("_id")
        if (explicit != null) return explicit.takeIf { idExists(database, table, it) }
        val keys = table.uniqueColumns.map { values.getAsString(it) ?: return null }
        val where = table.uniqueColumns.joinToString(" AND ") { "$it=?" }
        return database.query(
            table.path,
            arrayOf("_id"),
            where,
            keys.toTypedArray(),
            null,
            null,
            null,
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null }
    }

    private fun idExists(database: SQLiteDatabase, table: SyncTable, id: Long): Boolean =
        database.query(
            table.path,
            arrayOf("_id"),
            "_id=?",
            arrayOf(id.toString()),
            null,
            null,
            null,
        ).use { it.moveToFirst() }

    private fun markDirtyUnlessSyncAdapter(uri: Uri, values: ContentValues) {
        if (!isSyncAdapter(uri)) values.put("dirty", 1)
    }

    private fun isSyncAdapter(uri: Uri): Boolean =
        uri.getBooleanQueryParameter("caller_is_syncadapter", false)

    private fun tableUri(table: SyncTable): Uri =
        AUTHORITY_URI.buildUpon().appendPath(table.path).build()

    private fun notifyChanged(table: SyncTable) {
        requireNotNull(context).contentResolver.notifyChange(tableUri(table), null)
    }

    companion object {
        const val AUTHORITY = "com.smartisanos.sidebar.sync"
        const val METHOD_INITIALIZE = "initsqlitehelper"
        private const val METHOD_APPS_RECOVERY = "appsrecovery"
        private const val METHOD_RESOLVE_RECOVERY = "resolveinforecovery"
        val AUTHORITY_URI: Uri = Uri.parse("content://$AUTHORITY")
    }
}
