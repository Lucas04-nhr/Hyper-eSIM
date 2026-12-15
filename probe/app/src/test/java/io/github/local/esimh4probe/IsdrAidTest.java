// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import org.junit.After;
import org.junit.Test;

public class IsdrAidTest {
    @After
    public void forget() {
        IsdrAid.forget();
    }

    @Test
    public void standardAidComesFirst() {
        assertEquals(IsdrAid.STANDARD, IsdrAid.order(IsdrAid.PREF_AUTO, null)[0]);
    }

    @Test
    public void lastWorkingAidComesFirstInAutomaticMode() {
        assertEquals(IsdrAid.ESTK_SE0, IsdrAid.order(IsdrAid.PREF_AUTO, IsdrAid.ESTK_SE0)[0]);
    }

    @Test
    public void explicitSelectionWinsOverLastWorkingAid() {
        assertEquals(IsdrAid.ESTK_SE1, IsdrAid.order(IsdrAid.PREF_SE1, IsdrAid.STANDARD)[0]);
        assertEquals(IsdrAid.ESTK_SE0, IsdrAid.order(IsdrAid.PREF_SE0, IsdrAid.ESTK_SE1)[0]);
    }

    @Test
    public void automaticSelectionUsesTheOnlySeWithAnEnabledProfile() {
        assertEquals("se0", IsdrAid.autoSe(true, false, "se1"));
        assertEquals("se1", IsdrAid.autoSe(false, true, "auto"));
    }

    @Test
    public void automaticSelectionStaysWhenThereIsNoClearChoice() {
        assertEquals("se1", IsdrAid.autoSe(false, false, "se1"));
        assertEquals("auto", IsdrAid.autoSe(true, true, "auto"));
        assertEquals("se1", IsdrAid.autoSe(true, null, "se1"));
    }

    @Test
    public void settingAppliesToCardsWithTwoSesOnly() {
        assertEquals("se1", IsdrAid.effectivePref("se1", IsdrAid.SES_TWO, "se0"));
        assertEquals("se0", IsdrAid.effectivePref("auto", IsdrAid.SES_TWO, "se0"));
        assertEquals("auto", IsdrAid.effectivePref("se1", IsdrAid.SES_ONE, "auto"));
        // Not known yet: never move away from an explicit setting
        assertEquals("se1", IsdrAid.effectivePref("se1", IsdrAid.SES_UNKNOWN, "auto"));
        assertEquals("auto", IsdrAid.effectivePref("auto", IsdrAid.SES_UNKNOWN, "se1"));
    }

    @Test
    public void everyOrderHasEachCandidateOnce() {
        int count = IsdrAid.order(IsdrAid.PREF_AUTO, null).length;
        for (String pref : new String[]{IsdrAid.PREF_AUTO, IsdrAid.PREF_SE0, IsdrAid.PREF_SE1}) {
            String[] order = IsdrAid.order(pref, "unknown");
            assertEquals(count, order.length);
            assertEquals(count, new HashSet<>(Arrays.asList(order)).size());
        }
    }

    @Test
    public void transientErrorNeverSwitchesTheSecureElement() {
        assertFalse(IsdrAid.mayTryAfterError(IsdrAid.PREF_SE1, IsdrAid.STANDARD));
        assertFalse(IsdrAid.mayTryAfterError(IsdrAid.PREF_SE0, IsdrAid.ESTK_SE1));
        assertFalse(IsdrAid.mayTryAfterError(IsdrAid.PREF_AUTO, IsdrAid.ESTK_SE1));
        assertTrue(IsdrAid.mayTryAfterError(IsdrAid.PREF_AUTO, IsdrAid.ESTK_SE0));
    }

    @Test
    public void resolvedAidIsForgottenWithTheCard() {
        assertTrue(IsdrAid.remember(IsdrAid.ESTK_SE0));
        assertFalse(IsdrAid.remember(IsdrAid.ESTK_SE0));
        IsdrAid.forget();
        assertNull(IsdrAid.resolved());
        assertEquals(IsdrAid.STANDARD, IsdrAid.order(IsdrAid.PREF_AUTO)[0]);
    }
}
