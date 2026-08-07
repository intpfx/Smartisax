package com.smartisanos.sidebar

import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.FooDisplayResultInfo
import com.android.internal.sidebar.ILauncher
import com.android.internal.sidebar.ISidebar
import com.smartisanos.sidebar.core.SidebarEvent
import com.smartisanos.sidebar.core.SidebarMode

internal class SidebarFrameworkCallback(
    private val dispatch: (SidebarEvent) -> Unit,
    private val windowHost: SidebarWindowHost,
) : ISidebar.Stub() {
    override fun onEnterSidebarMode(state: Int, flag: Int) {
        val mode = SidebarMode.entries.firstOrNull { it.wireValue == state } ?: return
        dispatch(SidebarEvent.FrameworkEntered(mode, animate = flag and 1 == 1))
    }

    override fun onExitSidebarMode(flag: Int) {
        dispatch(SidebarEvent.FrameworkExited(animate = flag and 1 == 1))
    }

    override fun resumeSidebar() = windowHost.dismissContent()

    override fun updateOngoing(
        name: ComponentName?,
        token: Int,
        pendingNumbers: Int,
        title: CharSequence?,
        pid: Int,
    ) = Unit

    override fun setEnabled(enabled: Boolean) = windowHost.setEnabled(enabled)

    override fun noticeSidebarIconFloat(token: ILauncher?, bundle: Bundle?): Bundle? = null

    override fun contentWindowOnTouch(action: Int, params: FloatArray?) = Unit

    override fun fooDisplay(result: FooDisplayResultInfo?) = windowHost.showDictionaryResult(result)

    override fun getSidebarBackground(): Bitmap? = null

    override fun handleSidebarShareList() = windowHost.toggleTopArea()

    override fun showGlobalShare(intent: Intent?) = windowHost.showGlobalShare(intent)

    override fun dismissFooResultDisplay() = windowHost.dismissDictionaryResult()
}
