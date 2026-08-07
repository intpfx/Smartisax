package com.smartisanos.sidebar.storage.db

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri

class IdeaPillsSyncProvider : ContentProvider() {
    private lateinit var database: BubbleDatabase

    override fun onCreate(): Boolean {
        database = BubbleDatabase(requireNotNull(context))
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor = database.readableDatabase.query(
        TABLE,
        projection,
        selection,
        selectionArgs,
        null,
        null,
        sortOrder ?: "weight DESC",
    )

    override fun getType(uri: Uri): String =
        "vnd.android.cursor.dir/vnd.sidebar.idea_pills_sync"

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        database.writableDatabase.delete(TABLE, null, null)

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    class BubbleDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, 1) {
        override fun onCreate(database: SQLiteDatabase) {
            database.execSQL(
                """
                    CREATE TABLE IF NOT EXISTS bubble (
                        _id INTEGER PRIMARY KEY,
                        type INTEGER,
                        color INTEGER,
                        todo_type INTEGER,
                        uri TEXT,
                        text TEXT,
                        time_stamp INTEGER,
                        sampling_rate INTEGER,
                        weight INTEGER
                    )
                """.trimIndent(),
            )
        }

        override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    companion object {
        const val DB_NAME = "bubbles"
        private const val TABLE = "bubble"
    }
}
