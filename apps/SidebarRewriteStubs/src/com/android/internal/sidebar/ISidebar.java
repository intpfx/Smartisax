package com.android.internal.sidebar;

import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Binder;
import android.os.Bundle;
import android.os.IInterface;
import android.os.IBinder;
import android.os.RemoteException;
import android.view.FooDisplayResultInfo;

/** Compile-only AIDL surface from framework.jar. */
public interface ISidebar extends IInterface {
    void onEnterSidebarMode(int state, int flag) throws RemoteException;

    void onExitSidebarMode(int flag) throws RemoteException;

    void resumeSidebar() throws RemoteException;

    void updateOngoing(
            ComponentName name,
            int token,
            int pendingNumbers,
            CharSequence title,
            int pid) throws RemoteException;

    void setEnabled(boolean enabled) throws RemoteException;

    Bundle noticeSidebarIconFloat(ILauncher token, Bundle bundle) throws RemoteException;

    void contentWindowOnTouch(int action, float[] params) throws RemoteException;

    void fooDisplay(FooDisplayResultInfo result) throws RemoteException;

    Bitmap getSidebarBackground() throws RemoteException;

    void handleSidebarShareList() throws RemoteException;

    void showGlobalShare(Intent intent) throws RemoteException;

    void dismissFooResultDisplay() throws RemoteException;

    abstract class Stub extends Binder implements ISidebar {
        public Stub() {}

        @Override
        public IBinder asBinder() {
            return this;
        }
    }
}
