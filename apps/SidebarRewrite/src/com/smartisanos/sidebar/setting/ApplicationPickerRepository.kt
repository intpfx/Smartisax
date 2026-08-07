package com.smartisanos.sidebar.setting

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri

internal class ApplicationPickerRepository(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver

    fun load(): List<PickerApp> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val candidates = appContext.packageManager.queryIntentActivities(launcherIntent, 0).map { info ->
            LauncherCandidate(
                packageName = info.activityInfo.packageName,
                componentName = info.activityInfo.name,
                label = info.loadLabel(appContext.packageManager).toString(),
            )
        }
        return ApplicationPickerModel.build(
            candidates = candidates,
            selected = selectedApps(),
            ownPackage = appContext.packageName,
        )
    }

    fun toggle(app: PickerApp): PickerToggleDecision {
        val decision = ApplicationPickerModel.decideToggle(app, selectedApps().size)
        when (decision) {
            PickerToggleDecision.ADD -> resolver.insert(
                APPS_URI,
                ContentValues().apply {
                    put("packagename", app.identity.packageName)
                    put("componentname", app.identity.componentName)
                    put("userid", app.identity.userId)
                    put("weight", nextWeight())
                    put("deleted", 0)
                },
            )

            PickerToggleDecision.REMOVE -> resolver.delete(
                APPS_URI,
                "packagename=? AND componentname=? AND userid=?",
                arrayOf(
                    app.identity.packageName,
                    app.identity.componentName,
                    app.identity.userId.toString(),
                ),
            )

            PickerToggleDecision.REJECT_LIMIT -> Unit
        }
        return decision
    }

    private fun selectedApps(): Set<AppIdentity> = resolver.query(
        APPS_URI,
        arrayOf("packagename", "componentname", "userid", "deleted"),
        "deleted=0",
        null,
        null,
    )?.use { cursor ->
        buildSet {
            while (cursor.moveToNext()) {
                add(AppIdentity(cursor.getString(0), cursor.getString(1), cursor.getInt(2)))
            }
        }
    }.orEmpty()

    private fun nextWeight(): Int = resolver.query(
        APPS_URI,
        arrayOf("MAX(weight)"),
        null,
        null,
        null,
    )?.use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) + 1 else 1 } ?: 1

    companion object {
        val APPS_URI: Uri = Uri.parse("content://com.smartisanos.sidebar.sync/apps")
    }
}
