package com.smartisanos.music.darkmode;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewParent;

/** Zero-size hook for layouts whose root is {@code <merge>}. */
public final class NightProbeView extends View {
    public NightProbeView(Context context) { super(context); }
    public NightProbeView(Context context, AttributeSet attrs) { super(context, attrs); }
    public NightProbeView(Context context, AttributeSet attrs, int style) { super(context, attrs, style); }
    public NightProbeView(Context context, AttributeSet attrs, int style, int res) { super(context, attrs, style, res); }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ViewParent parent = getParent();
        if (parent instanceof View) {
            MusicNightAdapter.schedule((View) parent);
        }
    }
}
