// Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
// Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.

package io.github.local.esimh4ui;

import android.os.Bundle;

/**
 * Theme settings page: dark mode, dynamic color, bars and the custom app background
 * ({@code ThemeScreen.kt}).
 */
public final class ThemeActivity extends ThemedActivity {
    public static final String EXTRA_SHOW_LANGUAGE = "show_language";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UiKit.applyEdgeToEdge(this, palette);
        ThemeScreen.setThemeContent(this, getIntent().getBooleanExtra(EXTRA_SHOW_LANGUAGE, true));
    }

    @Override
    protected boolean recreatesOnThemeChange() {
        // The page reads the settings as state; rebuilding it on return from the image picker would
        // also drop an import that is still running.
        return false;
    }
}
