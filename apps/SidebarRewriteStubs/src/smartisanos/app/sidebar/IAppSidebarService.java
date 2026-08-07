package smartisanos.app.sidebar;

import android.os.Binder;
import android.os.IInterface;
import android.os.IBinder;
import android.os.RemoteException;
import android.view.MagnificationSpecSmt;

/** Compile-only AIDL surface from framework.jar. */
public interface IAppSidebarService extends IInterface {
    void requestZoom(int mode, int reason) throws RemoteException;

    MagnificationSpecSmt requestGetSidebarData() throws RemoteException;

    abstract class Stub extends Binder implements IAppSidebarService {
        public Stub() {}

        @Override
        public IBinder asBinder() {
            return this;
        }
    }
}
