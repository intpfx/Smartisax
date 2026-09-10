#!/usr/bin/env python3
"""Generate a night-mode resource layer for the Smartisan MusicPlayer.

The stock APK has no ``values-night`` resources and pins its activity themes to
light variants.  This tool operates on an apktool decode and adds night-only
resource configurations.  It deliberately leaves smali, the manifest, assets,
and native libraries alone.
"""

from __future__ import annotations

import argparse
import copy
import json
import re
import xml.etree.ElementTree as ET
from pathlib import Path


ANDROID_NS = "http://schemas.android.com/apk/res/android"
ANDROID = f"{{{ANDROID_NS}}}"
ET.register_namespace("android", ANDROID_NS)

PALETTE_DEFAULT = {
    "music_dark_surface": "#ffffffff",
    "music_dark_surface_elevated": "#fff7f7f7",
    "music_dark_surface_pressed": "#ffe9e9e9",
    "music_dark_text_primary": "#e6000000",
    "music_dark_text_secondary": "#99000000",
    "music_dark_text_tertiary": "#66000000",
    "music_dark_divider": "#1a000000",
    "music_dark_icon_primary": "#cc000000",
    "music_dark_shadow": "#80ffffff",
}

PALETTE_NIGHT = {
    "music_dark_surface": "#ff101114",
    "music_dark_surface_elevated": "#ff1c1d21",
    "music_dark_surface_pressed": "#ff2a2b30",
    "music_dark_text_primary": "#fff4f4f5",
    "music_dark_text_secondary": "#ffb6b7bd",
    "music_dark_text_tertiary": "#ff8b8d94",
    "music_dark_divider": "#ff303137",
    "music_dark_icon_primary": "#fff2f2f7",
    "music_dark_shadow": "#66000000",
}

# Existing color resources used by the local library, player, queue, search,
# settings, and common dialog surfaces.  Accent and album-art overlay colors
# intentionally stay stock unless named here.
NIGHT_COLOR_OVERRIDES = {
    "artist_info_detail_color": "@color/music_dark_text_primary",
    "artist_info_title_color": "@color/music_dark_text_secondary",
    "bottom_line": "@color/music_dark_divider",
    "bright_foreground_disabled": "@color/music_dark_text_tertiary",
    "browser_history_item_title_color": "@color/music_dark_text_primary",
    "color_wave": "@color/music_dark_text_secondary",
    "complete_album_arts_bg": "@color/music_dark_surface",
    "complete_album_arts_divider": "@color/music_dark_divider",
    "divider_line_color": "@color/music_dark_divider",
    "download_big": "#ff3a3b40",
    "download_big2": "#ff4a4b51",
    "download_small": "#ff3a3b40",
    "download_small2": "#ff55565c",
    "editor_hint_text_color": "@color/music_dark_text_tertiary",
    "editor_text_color": "@color/music_dark_text_primary",
    "expand_textview_color": "@color/music_dark_text_primary",
    "footer_text_color": "@color/music_dark_text_tertiary",
    "genre_divider_color": "@color/music_dark_divider",
    "gray": "@color/music_dark_text_secondary",
    "gray_color": "@color/music_dark_text_secondary",
    "gray_null": "@color/music_dark_text_tertiary",
    "gridview_first_text_color": "@color/music_dark_text_primary",
    "gridview_second_text_color": "@color/music_dark_text_secondary",
    "highlight_text_color": "#ffff6b6f",
    "id3_tag_edit_text_color": "@color/music_dark_text_secondary",
    "id3_tag_title_text_color": "@color/music_dark_text_secondary",
    "info_page_album_name_color": "@color/music_dark_text_primary",
    "info_page_second_line_color": "@color/music_dark_text_secondary",
    "info_page_title_color": "@color/music_dark_text_primary",
    "light_bar_color": "@color/music_dark_surface_elevated",
    "list_item_first_line": "@color/music_dark_text_primary",
    "list_item_second_line": "@color/music_dark_text_secondary",
    "list_text_color_medium": "@color/music_dark_text_primary",
    "list_text_color_small": "@color/music_dark_text_secondary",
    "list_view_divider_color": "@color/music_dark_divider",
    "listview_divider_color": "@color/music_dark_divider",
    "listview_divider_color2": "@color/music_dark_divider",
    "lrc_highlight": "#ff7898e6",
    "lrc_normal_color": "@color/music_dark_text_secondary",
    "music_result_item_songs_color": "@color/music_dark_text_secondary",
    "music_result_item_text_summary_color": "@color/music_dark_text_tertiary",
    "nav_list_block_line": "@color/music_dark_divider",
    "nav_list_line": "@color/music_dark_divider",
    "nav_select_color": "#26ffffff",
    "net_playlist": "@color/music_dark_text_secondary",
    "netmusic_bg": "@color/music_dark_surface",
    "notification_action_color_filter": "@color/music_dark_text_secondary",
    "notification_icon_bg_color": "@color/music_dark_text_secondary",
    "play_back_grid_dialog_line_color": "@color/music_dark_divider",
    "radio_item_pressed_color": "@color/music_dark_surface_pressed",
    "rank_index_text_color": "@color/music_dark_text_secondary",
    "recognize_sub_tip_color": "@color/music_dark_text_tertiary",
    "result_item_contact_number_text_color": "@color/music_dark_text_tertiary",
    "result_item_text_color": "@color/music_dark_text_primary",
    "rights_detail_page_color": "@color/music_dark_surface",
    "ripple_material_light": "#33ffffff",
    "router_default_color": "@color/music_dark_text_tertiary",
    "search_cancel_color": "@color/music_dark_text_secondary",
    "search_selection_background_normal": "#14ffffff",
    "search_selection_background_pressed": "@color/music_dark_surface_pressed",
    "search_text_color": "@color/music_dark_text_primary",
    "searchbar_text_hint_color": "@color/music_dark_text_tertiary",
    "searchbar_text_hint_disable_color": "#ff5b5c62",
    "secondary_text_default_material_light": "@color/music_dark_text_secondary",
    "setting_item_tips_color": "@color/music_dark_text_secondary",
    "setting_tip_color": "@color/music_dark_text_secondary",
    "small_radio_item_text_color": "@color/music_dark_text_primary",
    "song_description_color": "@color/music_dark_text_tertiary",
    "song_index_text_color": "@color/music_dark_text_secondary",
    "status_bar_color_music_main": "@color/music_dark_surface",
    "sub_title_text_color": "@color/music_dark_text_tertiary",
    "tab_first_column_bg_color": "@color/music_dark_surface_elevated",
    "text_color_white_and_gray_selector": "@color/music_dark_text_secondary",
    "title_color": "@color/music_dark_text_primary",
    "title_down_color": "@color/music_dark_text_secondary",
    "title_text_color": "@color/music_dark_text_secondary",
    "top_text_color": "@color/music_dark_text_tertiary",
    "track_name_color": "@color/music_dark_text_primary",
    "vip_center_divider_color": "@color/music_dark_divider",
    "vip_center_sub_text_color": "@color/music_dark_text_secondary",
    "vip_center_text_color": "@color/music_dark_text_primary",
    "voice_music_result_item_songs_color": "@color/music_dark_text_secondary",
    "voice_result_item_text_color": "@color/music_dark_text_primary",
    "voice_text_color": "@color/music_dark_text_secondary",
    "voice_top_text_color": "@color/music_dark_text_secondary",
    "xiami_web_view_bg_color": "@color/music_dark_surface",
}

THEME_PARENTS = {
    "ApplicationTheme": "@android:style/Theme.DeviceDefault.NoActionBar",
    "BaseActivityTheme": "@android:style/Theme.DeviceDefault.NoActionBar",
    "PlayListActivityTheme": "@android:style/Theme.DeviceDefault.NoActionBar",
    "PlayHolderActivityAnimationTheme": "@android:style/Theme.DeviceDefault",
    "CollectTagDialog": "@android:style/Theme.Holo.Dialog",
    "TabletActivityTheme": "@style/BaseActivityTheme",
    "TabletConfirmAlertDialogTheme": "@android:style/Theme.DeviceDefault.Dialog",
    "Theme.QuickQueue": "@android:style/Theme.DeviceDefault",
    "up_down_animation_theme": "@android:style/Theme.DeviceDefault.NoActionBar",
}

THEMES = {
    "ApplicationTheme",
    "AodioActivityTheme",
    "BaseActivityTheme",
    "CollectTagDialog",
    "PlayHolderActivityAnimationTheme",
    "PlayListActivityTheme",
    "SearchActivityTheme",
    "SearchBgTheme",
    "TabletActivityTheme",
    "TabletConfirmAlertDialogTheme",
    "Theme.QuickQueue",
    "WhiteBgTheme",
    "up_down_animation_theme",
}

PROFILE_BASELINE = "baseline"
PROFILE_DOT2 = "musicplayer-darkmode.2"
PROFILE_DOT3 = "musicplayer-darkmode.3"


def write_xml(path: Path, root: ET.Element) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    ET.indent(root, space="    ")
    ET.ElementTree(root).write(path, encoding="utf-8", xml_declaration=True)


def local_name(name: str) -> str:
    return name.rsplit("}", 1)[-1]


def neutral_color(value: str) -> tuple[int, int, int] | None:
    if not value.startswith("#"):
        return None
    raw = value[1:]
    if len(raw) in {3, 4}:
        raw = "".join(ch * 2 for ch in raw)
    if len(raw) == 6:
        raw = "ff" + raw
    if len(raw) != 8 or not re.fullmatch(r"[0-9a-fA-F]{8}", raw):
        return None
    alpha, red, green, blue = (int(raw[index : index + 2], 16) for index in range(0, 8, 2))
    if max(red, green, blue) - min(red, green, blue) > 8:
        return None
    return alpha, (red + green + blue) // 3, max(red, green, blue)


def night_text(value: str) -> str | None:
    parsed = neutral_color(value)
    if parsed is None:
        return None
    alpha, gray, _ = parsed
    if gray >= 0xD0:
        return None  # White text is usually selected text or sits on album art.
    if alpha >= 0xC0 and gray <= 0x5A:
        return "@color/music_dark_text_primary"
    if alpha >= 0x70 or gray <= 0xA0:
        return "@color/music_dark_text_secondary"
    return "@color/music_dark_text_tertiary"


def night_background(value: str) -> str | None:
    if value in {"@android:color/white", "@color/white"}:
        return "@color/music_dark_surface"
    parsed = neutral_color(value)
    if parsed is None:
        return None
    alpha, gray, _ = parsed
    if alpha >= 0xE0 and gray >= 0xD8:
        return "@color/music_dark_surface"
    if alpha < 0xE0 and gray >= 0x88:
        return "@color/music_dark_divider"
    return None


def transform_layout(source: Path, destination: Path) -> bool:
    root = ET.parse(source).getroot()
    changed = False
    for node in root.iter():
        for key, value in list(node.attrib.items()):
            name = local_name(key)
            replacement: str | None = None
            if name == "background":
                replacement = night_background(value)
            elif name == "textColor":
                replacement = night_text(value)
            elif name == "shadowColor" and neutral_color(value) is not None:
                replacement = "@color/music_dark_shadow"
            if replacement and replacement != value:
                node.set(key, replacement)
                changed = True
    if changed:
        write_xml(destination, root)
    return changed


def transform_value_xml(source: Path, destination: Path) -> bool:
    root = ET.parse(source).getroot()
    changed = False
    for node in root.iter():
        tag = local_name(node.tag)
        for key, value in list(node.attrib.items()):
            name = local_name(key)
            replacement: str | None = None
            if name == "drawable" and value in {"@android:color/white", "@color/white"}:
                replacement = "@color/music_dark_surface"
            elif name == "color":
                if tag == "solid":
                    replacement = night_background(value)
                elif tag == "stroke":
                    if value == "@android:color/white" or neutral_color(value) is not None:
                        replacement = "@color/music_dark_divider"
                elif tag == "item":
                    replacement = night_text(value)
            if replacement and replacement != value:
                node.set(key, replacement)
                changed = True
    if changed:
        write_xml(destination, root)
    return changed


def resources_xml(values: dict[str, str]) -> ET.Element:
    root = ET.Element("resources")
    for name, value in values.items():
        child = ET.SubElement(root, "color", {"name": name})
        child.text = value
    return root


def is_dot2_or_newer(profile: str) -> bool:
    return profile in {PROFILE_DOT2, PROFILE_DOT3}


def build_night_styles(decoded: Path, profile: str) -> ET.Element:
    source_root = ET.parse(decoded / "res/values/styles.xml").getroot()
    by_name = {style.attrib.get("name"): style for style in source_root.findall("style")}
    root = ET.Element("resources")
    for name in sorted(THEMES):
        if name not in by_name:
            raise SystemExit(f"missing stock style: {name}")
        style = copy.deepcopy(by_name[name])
        if name in THEME_PARENTS:
            style.set("parent", THEME_PARENTS[name])

        transparent = name in {"Theme.QuickQueue", "up_down_animation_theme"}
        background = "@android:color/transparent" if transparent else "@color/music_dark_surface"
        item_by_name = {item.attrib.get("name"): item for item in style.findall("item")}
        for item_name, item_value in (
            ("android:windowBackground", background),
            ("android:statusBarColor", "@color/music_dark_surface"),
            ("android:navigationBarColor", "@color/music_dark_surface"),
            ("android:windowLightStatusBar", "false"),
            ("android:windowLightNavigationBar", "false"),
        ):
            item = item_by_name.get(item_name)
            if item is None:
                item = ET.SubElement(style, "item", {"name": item_name})
            item.text = item_value
        root.append(style)
    if is_dot2_or_newer(profile):
        name = "AudioPlayerText"
        if name not in by_name:
            raise SystemExit(f"missing stock style: {name}")
        style = copy.deepcopy(by_name[name])
        item_by_name = {item.attrib.get("name"): item for item in style.findall("item")}
        text_color = item_by_name.get("android:textColor")
        if text_color is None:
            text_color = ET.SubElement(style, "item", {"name": "android:textColor"})
        text_color.text = "@color/music_dark_text_secondary"
        root.append(style)
    return root


def manual_night_drawables(decoded: Path, profile: str) -> list[str]:
    out = decoded / "res/drawable-night"
    drawables: dict[str, str] = {
        "account_background.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_surface\" /></shape>",
        "background.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_surface\" /></shape>",
        "common_bg.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_surface\" /></shape>",
        "home_recommend_title_bg.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_surface_elevated\" /></shape>",
        "home_recommend_title_noline_bg.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_surface_elevated\" /></shape>",
        "list_item.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_surface\" /></shape>",
        "list_item_bg.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_surface\" /></shape>",
        "list_item_shadow.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_surface_pressed\" /></shape>",
        "list_item_bgwithoutphoto_down.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_surface_pressed\" /></shape>",
        "line_between.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_divider\" /></shape>",
        "dividing_line.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_divider\" /></shape>",
        "more_select_titlebar_bg.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_surface_elevated\" /></shape>",
        "more_select_titlebar_bg_shadow.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_divider\" /></shape>",
        "more_select_btn_bg.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_surface_elevated\" /></shape>",
        "search_cover_bg.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_surface\" /></shape>",
        "titlebar_bg.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_surface_elevated\" /><stroke android:width=\"1dp\" android:color=\"@color/music_dark_divider\" /></shape>",
        "white_bg.xml": "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\"><solid android:color=\"@color/music_dark_surface\" /></shape>",
    }

    selector = """<selector xmlns:android=\"http://schemas.android.com/apk/res/android\">
    <item android:state_pressed=\"true\" android:drawable=\"@color/music_dark_surface_pressed\" />
    <item android:state_focused=\"true\" android:drawable=\"@color/music_dark_surface_pressed\" />
    <item android:drawable=\"@color/music_dark_surface\" />
</selector>"""
    drawables["listview_selector.xml"] = selector
    drawables["recyclerview_bg_selector.xml"] = selector
    drawables["list_item_bg_selector.xml"] = selector

    rounded_shapes = {
        "music_dark_list_top.xml": "<corners android:topLeftRadius=\"8dp\" android:topRightRadius=\"8dp\" />",
        "music_dark_list_middle.xml": "",
        "music_dark_list_bottom.xml": "<corners android:bottomLeftRadius=\"8dp\" android:bottomRightRadius=\"8dp\" />",
    }
    for filename, corners in rounded_shapes.items():
        drawables[filename] = (
            "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\">"
            "<solid android:color=\"@color/music_dark_surface_elevated\" />"
            f"{corners}</shape>"
        )
        pressed = filename.replace(".xml", "_pressed.xml")
        drawables[pressed] = (
            "<shape xmlns:android=\"http://schemas.android.com/apk/res/android\">"
            "<solid android:color=\"@color/music_dark_surface_pressed\" />"
            f"{corners}</shape>"
        )

    for index, position in ((1, "top"), (2, "middle"), (3, "bottom")):
        drawables[f"list_item4_{index}_selector.xml"] = f"""<selector xmlns:android=\"http://schemas.android.com/apk/res/android\">
    <item android:state_pressed=\"true\" android:drawable=\"@drawable/music_dark_list_{position}_pressed\" />
    <item android:drawable=\"@drawable/music_dark_list_{position}\" />
</selector>"""

    if is_dot2_or_newer(profile):
        vector_template = """<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"
    android:width=\"{size}dp\" android:height=\"{size}dp\"
    android:viewportWidth=\"24\" android:viewportHeight=\"24\">
    <path android:fillColor=\"{color}\" android:pathData=\"{path}\" />
</vector>"""
        repeat_path = (
            "M7,7h10v3l4,-4l-4,-4v3H5v6h2V7z "
            "M17,17H7v-3l-4,4l4,4v-3h12v-6h-2v4z"
        )
        repeat_one_path = repeat_path + " M13,15V9h-1l-2,1v1h1.5v4z"
        shuffle_path = (
            "M10.59,9.17L5.41,4L4,5.41l5.17,5.17z "
            "M14.5,4l2.04,2.04L4,18.59L5.41,20L17.96,7.46L20,9.5V4z "
            "M14.83,13.41l-1.41,1.41l3.13,3.13L14.5,20H20v-5.5l-2.04,2.04z"
        )
        more_path = (
            "M6,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2s2,-0.9 2,-2s-0.9,-2 -2,-2z "
            "M12,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2s2,-0.9 2,-2s-0.9,-2 -2,-2z "
            "M18,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2s2,-0.9 2,-2s-0.9,-2 -2,-2z"
        )
        for filename, path, color in (
            ("btn_playing_cycle_off.xml", repeat_path, "@color/music_dark_text_secondary"),
            ("btn_playing_cycle_on.xml", repeat_path, "@color/music_dark_accent"),
            ("btn_playing_repeat_on.xml", repeat_one_path, "@color/music_dark_accent"),
            ("btn_playing_shuffle_off.xml", shuffle_path, "@color/music_dark_text_secondary"),
            ("btn_playing_shuffle_on.xml", shuffle_path, "@color/music_dark_accent"),
        ):
            drawables[filename] = vector_template.format(size="56", color=color, path=path)
        drawables["music_dark_more_button.xml"] = vector_template.format(
            size="30", color="@color/music_dark_text_secondary", path=more_path
        )
        drawables["music_dark_more_button_pressed.xml"] = vector_template.format(
            size="30", color="@color/music_dark_text_primary", path=more_path
        )
        more_selector = """<selector xmlns:android=\"http://schemas.android.com/apk/res/android\">
    <item android:state_pressed=\"true\" android:drawable=\"@drawable/music_dark_more_button_pressed\" />
    <item android:drawable=\"@drawable/music_dark_more_button\" />
</selector>"""
        drawables["btn_more_selector.xml"] = more_selector
        drawables["more_btn_selector.xml"] = more_selector

    written: list[str] = []
    for filename, contents in sorted(drawables.items()):
        root = ET.fromstring(contents)
        write_xml(out / filename, root)
        written.append(filename)
    return written


def node_with_id(root: ET.Element, resource_id: str) -> ET.Element:
    expected = f"@id/{resource_id}"
    matches = [node for node in root.iter() if node.attrib.get(ANDROID + "id") == expected]
    if len(matches) != 1:
        raise SystemExit(f"expected one {expected} node, found {len(matches)}")
    return matches[0]


def apply_dot2_night_layouts(decoded: Path) -> list[str]:
    targets = {
        "now_playing_layout.xml",
        "playing_now_item.xml",
        "album_detail_header.xml",
        "artist_detail_header.xml",
        "a_playback.xml",
    }
    written: list[str] = []
    for filename in sorted(targets):
        destination = decoded / "res/layout-night" / filename
        source = destination if destination.is_file() else decoded / "res/layout" / filename
        if not source.is_file():
            raise SystemExit(f"missing target layout: {filename}")
        root = ET.parse(source).getroot()
        root.set(ANDROID + "background", "@color/music_dark_surface")
        if filename == "now_playing_layout.xml":
            node_with_id(root, "list").set(ANDROID + "background", "@color/music_dark_surface")
        elif filename == "playing_now_item.xml":
            root.set(ANDROID + "background", "@color/music_dark_surface")
        elif filename in {"album_detail_header.xml", "artist_detail_header.xml"}:
            node_with_id(root, "rl_net_album").set(
                ANDROID + "background", "@color/music_dark_surface"
            )
            if filename == "artist_detail_header.xml":
                node_with_id(root, "artist_info").set(
                    ANDROID + "background", "@color/music_dark_surface"
                )
        elif filename == "a_playback.xml":
            titlebars = [
                node
                for node in root.iter()
                if local_name(node.tag).rsplit(".", 1)[-1] == "TitleBar"
            ]
            if len(titlebars) != 1:
                raise SystemExit(f"expected one playback TitleBar, found {len(titlebars)}")
            titlebars[0].set(ANDROID + "background", "@drawable/titlebar_bg")
        write_xml(destination, root)
        written.append(filename)
    return written


RUNTIME_PACKAGE = "com.smartisanos.music.darkmode"
RUNTIME_ROOTS = {
    "a_music_main.xml": "NightRelativeLayout",
    "a_playback.xml": "NightFrameLayout",
    "account_activity_layout.xml": "NightRelativeLayout",
    "account_activity_layout_tablet.xml": "NightRelativeLayout",
    "act_title.xml": "NightRelativeLayout",
    "album_detail_header.xml": "NightLinearLayout",
    "artist_detail_header.xml": "NightLinearLayout",
    "f_play_list.xml": "NightRelativeLayout",
    "local_song_action_more.xml": "NightLinearLayout",
    "more_action.xml": "NightLinearLayout",
    "more_local_action.xml": "NightLinearLayout",
    "now_playing_layout.xml": "NightLinearLayout",
    "play_back_more_action.xml": "NightLinearLayout",
    "settings_layout.xml": "NightScrollView",
}
RUNTIME_MERGE_PROBES = {
    "f_album_detail.xml",
    "f_artist_detail.xml",
}


def apply_dot3_runtime_layouts(decoded: Path) -> list[str]:
    written: list[str] = []
    for filename, runtime_root in sorted(RUNTIME_ROOTS.items()):
        destination = decoded / "res/layout-night" / filename
        source = destination if destination.is_file() else decoded / "res/layout" / filename
        if not source.is_file():
            raise SystemExit(f"missing runtime target layout: {filename}")
        root = ET.parse(source).getroot()
        if root.tag == "merge":
            raise SystemExit(f"runtime root target unexpectedly uses merge: {filename}")
        root.tag = f"{RUNTIME_PACKAGE}.{runtime_root}"
        root.set(ANDROID + "background", "@color/music_dark_surface")
        write_xml(destination, root)
        written.append(filename)

    for filename in sorted(RUNTIME_MERGE_PROBES):
        destination = decoded / "res/layout-night" / filename
        source = destination if destination.is_file() else decoded / "res/layout" / filename
        if not source.is_file():
            raise SystemExit(f"missing runtime merge target layout: {filename}")
        root = ET.parse(source).getroot()
        if root.tag != "merge":
            raise SystemExit(f"runtime merge target changed root type: {filename}")
        probe = ET.SubElement(root, f"{RUNTIME_PACKAGE}.NightProbeView")
        probe.set(ANDROID + "layout_width", "0dp")
        probe.set(ANDROID + "layout_height", "0dp")
        probe.set(ANDROID + "visibility", "gone")
        probe.set(ANDROID + "importantForAccessibility", "no")
        write_xml(destination, root)
        written.append(filename)
    return written


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("decoded", type=Path)
    parser.add_argument("--report", type=Path, required=True)
    parser.add_argument(
        "--profile",
        choices=(PROFILE_BASELINE, PROFILE_DOT2, PROFILE_DOT3),
        default=PROFILE_BASELINE,
    )
    args = parser.parse_args()

    decoded = args.decoded.resolve()
    if not (decoded / "apktool.yml").is_file():
        raise SystemExit(f"not an apktool decode: {decoded}")

    default_colors = dict(PALETTE_DEFAULT)
    night_colors = dict(PALETTE_NIGHT)
    if is_dot2_or_newer(args.profile):
        default_colors["music_dark_accent"] = "#ff7898e6"
        night_colors["music_dark_accent"] = "#ff7898e6"
    write_xml(decoded / "res/values/music_darkmode.xml", resources_xml(default_colors))
    night_colors.update(NIGHT_COLOR_OVERRIDES)
    if args.profile == PROFILE_DOT3:
        night_colors["playing_queue_color"] = "@color/music_dark_surface"
    write_xml(decoded / "res/values-night/colors.xml", resources_xml(night_colors))
    night_styles = build_night_styles(decoded, args.profile)
    write_xml(decoded / "res/values-night/styles.xml", night_styles)

    layout_files: list[str] = []
    for source in sorted((decoded / "res/layout").glob("*.xml")):
        destination = decoded / "res/layout-night" / source.name
        if transform_layout(source, destination):
            layout_files.append(source.name)
    targeted_layouts: list[str] = []
    if is_dot2_or_newer(args.profile):
        targeted_layouts = apply_dot2_night_layouts(decoded)
        layout_files = sorted(set(layout_files) | set(targeted_layouts))
    runtime_layouts: list[str] = []
    if args.profile == PROFILE_DOT3:
        runtime_layouts = apply_dot3_runtime_layouts(decoded)
        layout_files = sorted(set(layout_files) | set(runtime_layouts))

    generated_value_files: list[str] = []
    for resource_type in ("color", "drawable"):
        source_dir = decoded / f"res/{resource_type}"
        if not source_dir.is_dir():
            continue
        for source in sorted(source_dir.glob("*.xml")):
            destination = decoded / f"res/{resource_type}-night" / source.name
            if transform_value_xml(source, destination):
                generated_value_files.append(f"{resource_type}-night/{source.name}")

    manual = manual_night_drawables(decoded, args.profile)
    report = {
        "profile": args.profile,
        "mode": "resource-only-night-config",
        "default_palette_count": len(default_colors),
        "night_color_count": len(night_colors),
        "night_style_count": len(night_styles.findall("style")),
        "night_layout_count": len(layout_files),
        "night_layouts": layout_files,
        "targeted_night_layouts": targeted_layouts,
        "runtime_adapter_layouts": runtime_layouts,
        "generated_value_xml_count": len(generated_value_files),
        "generated_value_xml": generated_value_files,
        "manual_night_drawable_count": len(manual),
        "manual_night_drawables": manual,
        "dex_changed": False,
        "runtime_dex_required": args.profile == PROFILE_DOT3,
        "manifest_changed": False,
        "known_code_color_residuals": [
            "RadioFragment.setBackgroundColor(-1)",
            "SearchFragment.setTextColor(0x66000000)",
            "SearchTabletFragment.setTextColor(0x66000000)",
            "PlaybackSeekBar Color.parseColor(#737272)",
            "MusicMain StatusBarUtils OEM 0x40 system-ui flag",
            "legacy raster icons outside the targeted playback/list overflow set are not globally retinted",
            "Smartisan TabSwitcher/BottomBar widgets are not patched by the narrow TitleBar/List/Switch/Tips adapter",
        ],
    }
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps(report, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
