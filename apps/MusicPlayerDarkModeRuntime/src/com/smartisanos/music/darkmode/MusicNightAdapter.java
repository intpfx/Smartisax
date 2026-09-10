package com.smartisanos.music.darkmode;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.ColorStateList;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.TextView;
import java.lang.reflect.Method;

/** Android boundary for the night-only Smartisan widget adapter. */
public final class MusicNightAdapter {
    static final int SURFACE = 0xff101114;
    static final int SURFACE_ELEVATED = 0xff1c1d21;
    static final int PRIMARY = 0xfff4f4f5;
    static final int SECONDARY = 0xffb6b7bd;
    static final int ACCENT = 0xfff05c61;
    static final int SWITCH_TRACK = 0xff4a2d31;

    private MusicNightAdapter() {}

    public static void schedule(View root) {
        if (!isNight(root)) {
            return;
        }
        apply(root);
        root.post(new ApplyRunnable(root));
        root.postDelayed(new ApplyRunnable(root), 250L);
        root.postDelayed(new ApplyRunnable(root), 1000L);
    }

    public static void apply(View root) {
        if (!isNight(root)) {
            return;
        }
        applyWindow(root);
        applyNode(root, NightRolePolicy.ROLE_NONE);
    }

    private static boolean isNight(View view) {
        return NightRolePolicy.isNight(view.getResources().getConfiguration().uiMode);
    }

    private static void applyNode(View view, int inheritedRole) {
        int ownRole = NightRolePolicy.roleForClassName(view.getClass().getName());
        int effectiveRole = ownRole == NightRolePolicy.ROLE_NONE ? inheritedRole : ownRole;
        String idName = resourceEntryName(view);
        int surface = NightRolePolicy.surfaceForIdName(idName);

        if (ownRole == NightRolePolicy.ROLE_TITLE_BAR) {
            tintBackground(view, SURFACE_ELEVATED);
        } else if (ownRole == NightRolePolicy.ROLE_LIST) {
            tintBackground(view, view instanceof ViewGroup ? SURFACE_ELEVATED : SURFACE);
        } else if (surface == NightRolePolicy.SURFACE_ELEVATED) {
            view.setBackgroundColor(SURFACE_ELEVATED);
        } else if (surface == NightRolePolicy.SURFACE_BASE) {
            view.setBackgroundColor(SURFACE);
        }

        if (view instanceof TextView) {
            TextView text = (TextView) view;
            int tone = NightRolePolicy.textToneForIdName(idName);
            if (ownRole == NightRolePolicy.ROLE_TIPS || effectiveRole == NightRolePolicy.ROLE_TIPS) {
                text.setTextColor(SECONDARY);
            } else if (tone == NightRolePolicy.TONE_PRIMARY) {
                text.setTextColor(PRIMARY);
            } else if (tone == NightRolePolicy.TONE_SECONDARY) {
                text.setTextColor(SECONDARY);
            } else if (effectiveRole == NightRolePolicy.ROLE_TITLE_BAR) {
                float scaledDensity = text.getResources().getDisplayMetrics().scaledDensity;
                float textSizeSp = scaledDensity > 0.0f ? text.getTextSize() / scaledDensity : 0.0f;
                text.setTextColor(textSizeSp >= 17.0f ? PRIMARY : SECONDARY);
            } else if (effectiveRole == NightRolePolicy.ROLE_LIST) {
                text.setTextColor(PRIMARY);
            }
        }

        if (ownRole == NightRolePolicy.ROLE_SWITCH) {
            tintSwitch(view);
        }
        if (view instanceof ImageView && effectiveRole == NightRolePolicy.ROLE_TITLE_BAR) {
            ((ImageView) view).setColorFilter(SECONDARY, PorterDuff.Mode.SRC_IN);
        }

        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) {
                applyNode(group.getChildAt(index), effectiveRole);
            }
        }
    }

    private static void tintBackground(View view, int color) {
        Drawable background = view.getBackground();
        if (background == null) {
            view.setBackgroundColor(color);
            return;
        }
        background = background.mutate();
        background.setTint(color);
        view.setBackground(background);
    }

    private static void tintSwitch(View view) {
        int[][] states = new int[][] {
            new int[] {android.R.attr.state_enabled, android.R.attr.state_checked},
            new int[] {android.R.attr.state_enabled, -android.R.attr.state_checked},
            new int[] {-android.R.attr.state_enabled},
        };
        ColorStateList thumb = new ColorStateList(states, new int[] {ACCENT, SECONDARY, 0xff66676d});
        ColorStateList track = new ColorStateList(states, new int[] {SWITCH_TRACK, 0xff3a3b40, 0xff2a2b30});
        Drawable background = view.getBackground();
        if (background != null) {
            background = background.mutate();
            background.setTintList(track);
            view.setBackground(background);
        }
        if (view instanceof CompoundButton) {
            ((CompoundButton) view).setButtonTintList(thumb);
        }
        invokeTint(view, "setThumbTintList", thumb);
        invokeTint(view, "setTrackTintList", track);
        tintDrawableFromGetter(view, "getThumbDrawable", thumb);
        tintDrawableFromGetter(view, "getTrackDrawable", track);
    }

    private static void invokeTint(View view, String methodName, ColorStateList colors) {
        try {
            Method method = view.getClass().getMethod(methodName, ColorStateList.class);
            method.invoke(view, colors);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Smartisan releases expose different SwitchEx skins; drawable fallback follows.
        }
    }

    private static void tintDrawableFromGetter(View view, String methodName, ColorStateList colors) {
        try {
            Method method = view.getClass().getMethod(methodName);
            Object result = method.invoke(view);
            if (result instanceof Drawable) {
                ((Drawable) result).mutate().setTintList(colors);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // The narrow adapter must not fail inflation when an OEM method is absent.
        }
    }

    private static String resourceEntryName(View view) {
        if (view.getId() == View.NO_ID) {
            return "";
        }
        try {
            return view.getResources().getResourceEntryName(view.getId());
        } catch (RuntimeException ignored) {
            return "";
        }
    }

    @SuppressWarnings("deprecation")
    private static void applyWindow(View root) {
        Activity activity = activityFrom(root.getContext());
        if (activity == null) {
            return;
        }
        Window window = activity.getWindow();
        window.setStatusBarColor(SURFACE_ELEVATED);
        int flags = window.getDecorView().getSystemUiVisibility();
        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        window.getDecorView().setSystemUiVisibility(flags);
    }

    private static Activity activityFrom(Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof Activity) {
                return (Activity) current;
            }
            Context next = ((ContextWrapper) current).getBaseContext();
            if (next == current) {
                break;
            }
            current = next;
        }
        return current instanceof Activity ? (Activity) current : null;
    }

    private static final class ApplyRunnable implements Runnable {
        private final View root;

        ApplyRunnable(View root) {
            this.root = root;
        }

        @Override
        public void run() {
            MusicNightAdapter.apply(root);
        }
    }
}
