// Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
// Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.

package io.github.local.esimh4probe;

import android.os.Bundle;
import io.github.local.esimh4ui.ThemedActivity;
import io.github.local.esimh4ui.UiKit;

/**
 * About page with the HyperOS background effect ({@code AboutScreen.kt}), opened from the settings
 * tab.
 */
public final class AboutActivity extends ThemedActivity {
    private final AboutLogExport logExport = new AboutLogExport(this);

    void onHeaderTap() {
        logExport.onHeaderTap();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UiKit.applyEdgeToEdge(this, palette);
        AboutScreen.setAboutContent(this, palette.isNight);
    }
}
