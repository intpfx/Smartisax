package smartisanos.view;

import android.content.Context;
import android.graphics.Rect;
import android.widget.FrameLayout;

public class ActivityStackView extends FrameLayout {
    public ActivityStackView(Context context) {
        super(context);
    }

    public ActivityStackView setLaunchBound(Rect launchBound) {
        return this;
    }

    public ActivityStackView setLaunchRotation(int rotation) {
        return this;
    }

    public ActivityStackView setLaunchNotTouchable(boolean notTouchable) {
        return this;
    }

    public ActivityStackView setLaunchWithoutStatusBar(boolean withoutStatusBar) {
        return this;
    }

    public void setSyncLoad(boolean syncLoad) {
    }

    public void startTask(int taskId) {
    }

    public void clearContent(boolean moveToBack) {
    }
}
