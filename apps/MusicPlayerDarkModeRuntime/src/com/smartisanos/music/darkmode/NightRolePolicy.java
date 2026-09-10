package com.smartisanos.music.darkmode;

/** Pure classification policy used by the narrow MusicPlayer night adapter. */
public final class NightRolePolicy {
    public static final int ROLE_NONE = 0;
    public static final int ROLE_TITLE_BAR = 1;
    public static final int ROLE_LIST = 2;
    public static final int ROLE_SWITCH = 3;
    public static final int ROLE_TIPS = 4;

    public static final int TONE_NONE = 0;
    public static final int TONE_PRIMARY = 1;
    public static final int TONE_SECONDARY = 2;

    public static final int SURFACE_NONE = 0;
    public static final int SURFACE_BASE = 1;
    public static final int SURFACE_ELEVATED = 2;

    private static final int UI_MODE_NIGHT_MASK = 0x30;
    private static final int UI_MODE_NIGHT_YES = 0x20;

    private NightRolePolicy() {}

    public static boolean isNight(int uiMode) {
        return (uiMode & UI_MODE_NIGHT_MASK) == UI_MODE_NIGHT_YES;
    }

    public static int roleForClassName(String className) {
        if ("smartisanos.widget.TitleBar".equals(className)) {
            return ROLE_TITLE_BAR;
        }
        if ("smartisanos.widget.ListContentItemSwitch".equals(className)
                || "smartisanos.widget.ListContentItemText".equals(className)
                || "com.smartisanos.widget.smartList.HeadersListView".equals(className)
                || "com.smartisanos.music.views.BackgroundListView".equals(className)) {
            return ROLE_LIST;
        }
        if ("smartisanos.widget.SwitchEx".equals(className)) {
            return ROLE_SWITCH;
        }
        if ("smartisanos.widget.TipsView".equals(className)) {
            return ROLE_TIPS;
        }
        return ROLE_NONE;
    }

    public static int surfaceForIdName(String idName) {
        if ("tv_head".equals(idName)
                || "title_artist_info".equals(idName)
                || "ll_title_hot_songs".equals(idName)
                || "rl_add".equals(idName)) {
            return SURFACE_ELEVATED;
        }
        if ("scrollview".equals(idName)
                || "list".equals(idName)
                || "listview".equals(idName)
                || "rl_net_album".equals(idName)
                || "artist_info".equals(idName)) {
            return SURFACE_BASE;
        }
        return SURFACE_NONE;
    }

    public static int textToneForIdName(String idName) {
        if ("head".equals(idName)
                || "tv_count".equals(idName)
                || "album_name".equals(idName)
                || "artist_name".equals(idName)
                || "title_hot_songs".equals(idName)) {
            return TONE_PRIMARY;
        }
        if ("album_artist_name".equals(idName)
                || "album_id_tag".equals(idName)
                || "artist_area".equals(idName)
                || "artist_style".equals(idName)
                || "artist_info".equals(idName)) {
            return TONE_SECONDARY;
        }
        return TONE_NONE;
    }
}
