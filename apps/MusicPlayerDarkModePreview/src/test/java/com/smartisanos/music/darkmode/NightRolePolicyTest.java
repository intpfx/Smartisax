package com.smartisanos.music.darkmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class NightRolePolicyTest {
    @Test
    public void nightMaskIsExplicit() {
        assertTrue(NightRolePolicy.isNight(0x20));
        assertTrue(NightRolePolicy.isNight(0x22));
        assertFalse(NightRolePolicy.isNight(0x10));
        assertFalse(NightRolePolicy.isNight(0x00));
    }

    @Test
    public void onlyNarrowOemClassesAreClassified() {
        assertEquals(
                NightRolePolicy.ROLE_TITLE_BAR,
                NightRolePolicy.roleForClassName("smartisanos.widget.TitleBar"));
        assertEquals(
                NightRolePolicy.ROLE_LIST,
                NightRolePolicy.roleForClassName("smartisanos.widget.ListContentItemSwitch"));
        assertEquals(
                NightRolePolicy.ROLE_SWITCH,
                NightRolePolicy.roleForClassName("smartisanos.widget.SwitchEx"));
        assertEquals(
                NightRolePolicy.ROLE_TIPS,
                NightRolePolicy.roleForClassName("smartisanos.widget.TipsView"));
        assertEquals(
                NightRolePolicy.ROLE_NONE,
                NightRolePolicy.roleForClassName("android.widget.TextView"));
    }

    @Test
    public void auditedSurfaceIdsHaveDeterministicRoles() {
        assertEquals(
                NightRolePolicy.SURFACE_ELEVATED,
                NightRolePolicy.surfaceForIdName("tv_head"));
        assertEquals(
                NightRolePolicy.SURFACE_BASE,
                NightRolePolicy.surfaceForIdName("rl_net_album"));
        assertEquals(
                NightRolePolicy.TONE_PRIMARY,
                NightRolePolicy.textToneForIdName("album_name"));
        assertEquals(
                NightRolePolicy.TONE_SECONDARY,
                NightRolePolicy.textToneForIdName("artist_info"));
        assertEquals(
                NightRolePolicy.SURFACE_NONE,
                NightRolePolicy.surfaceForIdName("album_image"));
    }
}
