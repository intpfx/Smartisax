package smartisanos.widget.sectormenu;

import android.content.Intent;
import android.os.Parcel;
import android.os.Parcelable;

/** Compile-only signatures from framework.jar; this class must never be packaged. */
public class ShortcutIconInfo implements Parcelable {
    public ShortcutIconInfo() {}

    public void setId(long value) {}
    public void setPackageName(String value) {}
    public void setIntent(Intent value) {}
    public void setShortcutId(String value) {}
    public void setTitle(String value) {}
    public void setResId(int value) {}
    public void setShorcutShortLabel(String value) {}
    public void setShorcutLongLabel(String value) {}
    public void setShorcutDisablemessage(String value) {}

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {}
}
