package com.smartisanos.music.darkmode;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.RelativeLayout;

public final class NightRelativeLayout extends RelativeLayout {
    public NightRelativeLayout(Context context) { super(context); }
    public NightRelativeLayout(Context context, AttributeSet attrs) { super(context, attrs); }
    public NightRelativeLayout(Context context, AttributeSet attrs, int style) { super(context, attrs, style); }
    public NightRelativeLayout(Context context, AttributeSet attrs, int style, int res) { super(context, attrs, style, res); }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        setBackgroundColor(MusicNightAdapter.SURFACE);
        MusicNightAdapter.schedule(this);
    }
}
