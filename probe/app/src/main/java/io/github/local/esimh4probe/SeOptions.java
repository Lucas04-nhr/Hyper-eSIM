// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * What the SE setting of eSTK.me cards offers. The values are those of {@code action.sh isdr_se}.
 * No Android imports, so the JVM unit tests cover it.
 */
final class SeOptions {
    /** {@code IsdrAid.SES_*} of the inserted card. */
    final int count;
    /** The SE that the LPA uses now, or "auto" when the card has no clear choice. */
    final String inUse;
    /** The value to show as selected; always one of {@link #values}. */
    final String selected;
    /** More than one only when there is something to choose. */
    final List<String> values;

    SeOptions(int count, String inUse, String setting) {
        this.count = count;
        this.inUse = inUse;
        boolean explicit = name(setting) != null;
        if (count == IsdrAid.SES_TWO) {
            values = Arrays.asList(IsdrAid.PREF_AUTO, IsdrAid.PREF_SE0, IsdrAid.PREF_SE1);
        } else if (count == IsdrAid.SES_UNKNOWN && explicit) {
            // The setting is still in force, so it must be possible to go back to the automatic one.
            values = Arrays.asList(IsdrAid.PREF_AUTO, setting);
        } else {
            values = Collections.singletonList(IsdrAid.PREF_AUTO);
        }
        selected = explicit && values.contains(setting) ? setting : IsdrAid.PREF_AUTO;
    }

    /** The name of an SE in the app, or null for the automatic selection. */
    static String name(String value) {
        if (IsdrAid.PREF_SE0.equals(value)) return "SE0";
        if (IsdrAid.PREF_SE1.equals(value)) return "SE1";
        return null;
    }
}
