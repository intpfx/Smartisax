package smartisanos.api;

import android.view.WindowManager;

/** Compile-only signatures from framework.jar; this class must never be packaged. */
public final class LayoutParamsSmt {
    private LayoutParamsSmt() {}

    public static LayoutParamsSmt getInstance() {
        throw new UnsupportedOperationException("compile-only stub");
    }

    public void add_smartisanPrivateFlag(WindowManager.LayoutParams params, int flag) {
        throw new UnsupportedOperationException("compile-only stub");
    }

    public void set_isEatHomeKey(WindowManager.LayoutParams params, boolean enabled) {
        throw new UnsupportedOperationException("compile-only stub");
    }
}
