package com.android.internal.sidebar;

import android.os.IInterface;
import android.os.RemoteException;

/** Compile-only AIDL surface from framework.jar. */
public interface ILauncher extends IInterface {
    void setIconVisible(boolean visible) throws RemoteException;

    void setLaunchPadVisible(boolean visible, boolean anim) throws RemoteException;

    boolean isLaunchPadVisible() throws RemoteException;

    void notifyUpdateLaunchPadStatus() throws RemoteException;

    boolean isLaunchpadAlive() throws RemoteException;

    void launchShortcut(String packageName, String shortcutId, int userId) throws RemoteException;
}
