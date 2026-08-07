package com.smartisanos.sidebar.storage.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal class SidebarTableDatabase(
    context: Context,
    private val target: SyncTable,
) : SQLiteOpenHelper(context, target.databaseName, null, target.databaseVersion) {
    override fun onCreate(database: SQLiteDatabase) {
        database.execSQL(
            when (target) {
                SyncTable.APPS -> """
                    CREATE TABLE apps (
                        _id INTEGER PRIMARY KEY AUTOINCREMENT,
                        packagename TEXT,
                        componentname TEXT,
                        weight INTEGER,
                        userid INTEGER DEFAULT 0,
                        dirty INTEGER DEFAULT 0,
                        deleted INTEGER DEFAULT 0,
                        sync_id TEXT
                    )
                """.trimIndent()

                SyncTable.RESOLVE_INFO -> """
                    CREATE TABLE resolveinfo (
                        _id INTEGER PRIMARY KEY AUTOINCREMENT,
                        packagename TEXT,
                        names TEXT,
                        weight INTEGER,
                        userid INTEGER DEFAULT 0,
                        dirty INTEGER DEFAULT 0,
                        deleted INTEGER DEFAULT 0,
                        sync_id TEXT
                    )
                """.trimIndent()
            },
        )
    }

    override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        var version = oldVersion
        if (version < 2) {
            database.execSQL("ALTER TABLE ${target.path} ADD COLUMN userid INTEGER DEFAULT 0")
            version = 2
        }
        if (version < target.databaseVersion) {
            addColumnIfMissing(database, "dirty", "INTEGER DEFAULT 0")
            addColumnIfMissing(database, "deleted", "INTEGER DEFAULT 0")
            addColumnIfMissing(database, "sync_id", "TEXT")
        }
    }

    private fun addColumnIfMissing(database: SQLiteDatabase, name: String, declaration: String) {
        val exists = database.rawQuery("PRAGMA table_info(${target.path})", null).use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            generateSequence { if (cursor.moveToNext()) cursor else null }
                .any { it.getString(nameIndex) == name }
        }
        if (!exists) database.execSQL("ALTER TABLE ${target.path} ADD COLUMN $name $declaration")
    }
}
