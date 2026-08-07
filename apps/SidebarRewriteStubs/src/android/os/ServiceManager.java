package android.os;

/** Compile-only signature from the Smartisan R2 framework. */
public final class ServiceManager {
    private ServiceManager() {}

    public static IBinder getService(String name) {
        throw new UnsupportedOperationException("compile-only stub");
    }
}
