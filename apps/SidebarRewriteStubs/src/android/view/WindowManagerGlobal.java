package android.view;

/** Compile-only signatures from the Smartisan OS framework. */
public final class WindowManagerGlobal {
    private WindowManagerGlobal() {}

    public static WindowManagerGlobal getInstance() {
        throw new UnsupportedOperationException("compile-only stub");
    }

    public boolean isFooDisplayShowing() {
        throw new UnsupportedOperationException("compile-only stub");
    }

    public void showFooDisplay(WindowId windowId, int x, int y) {
        throw new UnsupportedOperationException("compile-only stub");
    }

    public void dismissFooDisplay() {
        throw new UnsupportedOperationException("compile-only stub");
    }
}
