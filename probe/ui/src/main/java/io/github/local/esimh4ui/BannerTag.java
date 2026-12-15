// Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
// Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.

package io.github.local.esimh4ui;

/** Pill tag of the home status card; {@code accent} tags use the solid accent color. */
public final class BannerTag {
    final String label;
    final boolean accent;

    public BannerTag(String label, boolean accent) {
        this.label = label;
        this.accent = accent;
    }
}
