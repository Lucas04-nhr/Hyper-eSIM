// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class SeOptionsTest {
    @Test
    public void twoSesOfferEveryValue() {
        SeOptions options = new SeOptions(IsdrAid.SES_TWO, "se1", "se1");
        assertEquals(Arrays.asList("auto", "se0", "se1"), options.values);
        assertEquals("se1", options.selected);
    }

    @Test
    public void otherCardsOnlyHaveTheAutomaticSelection() {
        SeOptions options = new SeOptions(IsdrAid.SES_ONE, "auto", "se1");
        assertEquals(Collections.singletonList("auto"), options.values);
        assertEquals("auto", options.selected);
    }

    @Test
    public void explicitSettingCanBeResetWhileTheCardIsUnknown() {
        SeOptions options = new SeOptions(IsdrAid.SES_UNKNOWN, "se1", "se1");
        assertEquals(Arrays.asList("auto", "se1"), options.values);
        assertEquals("se1", options.selected);
        assertEquals(1, new SeOptions(IsdrAid.SES_UNKNOWN, "auto", "auto").values.size());
    }

    @Test
    public void namesMatchTheCard() {
        assertEquals("SE0", SeOptions.name("se0"));
        assertEquals("SE1", SeOptions.name("se1"));
        assertNull(SeOptions.name("auto"));
    }
}
