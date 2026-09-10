package com.smartisanos.music.darkmode;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.ScrollView;

public final class NightScrollView extends ScrollView {
    public NightScrollView(Context context) { super(context); }
    public NightScrollView(Context context, AttributeSet attrs) { super(context, attrs); }
    public NightScrollView(Context context, AttributeSet attrs, int style) { super(context, attrs, style); }
    public NightScrollView(Context context, AttributeSet attrs, int style, int res) { super(context, attrs, style, res); }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        setBackgroundColor(MusicNightAdapter.SURFACE);
        MusicNightAdapter.schedule(this);
    }
}
