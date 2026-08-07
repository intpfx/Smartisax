package com.smartisanos.sidebar.storage

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.Parcelable
import android.provider.Settings
import com.smartisanos.sidebar.setting.SettingActivity
import smartisanos.widget.sectormenu.ShortcutIconInfo

class ForceTouchProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != REQUEST_QUERY_APP_SHORTCUTS) return null
        val context = requireNotNull(context)
        val labelId = context.resources.getIdentifier(
            "enable_onestep",
            "string",
            context.packageName,
        )
        val label = if (labelId == 0) "一步" else context.getString(labelId)
        val iconId = context.resources.getIdentifier(
            "forcetouch_onestep_start",
            "drawable",
            context.packageName,
        )
        val shortcut = ShortcutIconInfo().apply {
            setId(0L)
            setPackageName(context.packageName)
            setIntent(Intent(Intent.ACTION_MAIN).setClass(context, SettingActivity::class.java))
            setShortcutId("setting")
            setTitle(label)
            setResId(iconId)
            setShorcutShortLabel(label)
            setShorcutLongLabel(label)
            setShorcutDisablemessage(label)
        }
        return Bundle().apply {
            putParcelableArrayList("shortcut_list", arrayListOf<Parcelable>(shortcut))
            putBoolean(
                "islogin",
                Settings.Global.getInt(context.contentResolver, "side_bar_mode", 1) == 1,
            )
        }
    }

    override fun getType(uri: Uri): String? = null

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

    private companion object {
        const val REQUEST_QUERY_APP_SHORTCUTS = "query_app_shortcuts"
    }
}
