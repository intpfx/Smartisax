package android.view;

import android.graphics.Rect;
import android.os.Parcelable;

/** Compile-only field contract from the Smartisan OS framework. */
public abstract class FooDisplayResultInfo implements Parcelable {
    public int displayId;
    public boolean fromFooDisplay;
    public int pointX;
    public int pointY;
    public Rect rect;
    public CharSequence result;
    public boolean valid;
    public CharSequence windowTitle;
}
