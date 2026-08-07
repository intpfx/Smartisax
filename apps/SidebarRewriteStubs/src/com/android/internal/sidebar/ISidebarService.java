package com.android.internal.sidebar;

import android.os.IInterface;
import android.os.IBinder;
import android.os.RemoteException;

/** Compile-only subset used by the rewrite; runtime resolution uses framework.jar. */
public interface ISidebarService extends IInterface {
    void registerSidebar(ISidebar callbacks) throws RemoteException;

    abstract class Stub {
        private Stub() {}

        public static ISidebarService asInterface(IBinder binder) {
            throw new UnsupportedOperationException("compile-only stub");
        }
    }
}
