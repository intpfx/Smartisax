package com.smartisanos.sidebar.storage

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import com.smartisanos.sidebar.SidebarRuntimeBridge

class SidebarCallProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        SidebarRuntimeBridge.call(method, arg, extras)
        return null
    }

    override fun getType(uri: Uri): String = when (uri.pathSegments.size) {
        1 -> "vnd.android.cursor.dir/vnd.sidebar.call"
        2 -> "vnd.android.cursor.item/vnd.sidebar.call"
        else -> throw IllegalArgumentException("Unknown URI: $uri")
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
