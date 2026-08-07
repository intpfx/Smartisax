package android.view;

import android.graphics.Rect;
import android.os.IRemoteCallback;
import android.os.Parcel;
import android.os.Parcelable;

/** Compile-only signature from framework.jar; this class must never be packaged. */
public class MagnificationSpecSmt implements Parcelable {
    public int type = -1;
    public float scaleX = 1.0f;
    public float scaleY = 1.0f;
    public float offsetX;
    public float offsetY;
    public boolean anim;
    public long duration;
    public Rect cropRect;
    public IRemoteCallback animCallback;

    public static MagnificationSpecSmt obtain() {
        throw new UnsupportedOperationException("compile-only stub");
    }

    public MagnificationSpecSmt type(int value) {
        throw new UnsupportedOperationException("compile-only stub");
    }

    public MagnificationSpecSmt offsetXY(float x, float y) {
        throw new UnsupportedOperationException("compile-only stub");
    }

    public MagnificationSpecSmt scale(float value) {
        throw new UnsupportedOperationException("compile-only stub");
    }

    public MagnificationSpecSmt anim(boolean enabled, long durationMillis) {
        throw new UnsupportedOperationException("compile-only stub");
    }

    public MagnificationSpecSmt cropRect(Rect value) {
        throw new UnsupportedOperationException("compile-only stub");
    }

    public MagnificationSpecSmt animCallback(IRemoteCallback callback) {
        throw new UnsupportedOperationException("compile-only stub");
    }

    public void setTo(MagnificationSpecSmt other) {
        throw new UnsupportedOperationException("compile-only stub");
    }

    @Override
    public int describeContents() {
        throw new UnsupportedOperationException("compile-only stub");
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        throw new UnsupportedOperationException("compile-only stub");
    }
}
