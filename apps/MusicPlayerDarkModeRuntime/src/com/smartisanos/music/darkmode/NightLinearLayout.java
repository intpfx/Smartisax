package com.smartisanos.music.darkmode;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.LinearLayout;

public final class NightLinearLayout extends LinearLayout {
    public NightLinearLayout(Context context) { super(context); }
    public NightLinearLayout(Context context, AttributeSet attrs) { super(context, attrs); }
    public NightLinearLayout(Context context, AttributeSet attrs, int style) { super(context, attrs, style); }
    public NightLinearLayout(Context context, AttributeSet attrs, int style, int res) { super(context, attrs, style, res); }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        setBackgroundColor(MusicNightAdapter.SURFACE);
        MusicNightAdapter.schedule(this);
    }
}
