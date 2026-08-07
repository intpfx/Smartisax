package android.os;

/** Compile-only AIDL surface from framework.jar. */
public interface IRemoteCallback extends IInterface {
    void sendResult(Bundle data) throws RemoteException;

    abstract class Stub extends Binder implements IRemoteCallback {
        public Stub() {}

        @Override
        public IBinder asBinder() {
            return this;
        }
    }
}
