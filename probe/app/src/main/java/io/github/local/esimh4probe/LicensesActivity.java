// Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
// Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.

package io.github.local.esimh4probe;

import android.os.Bundle;
import io.github.local.esimh4ui.ThemedActivity;
import io.github.local.esimh4ui.UiKit;

/**
 * Open source licenses page ({@code LicensesScreen.kt}), opened from the About page: the license
 * of this project and of each library in the app, one card per library ("1.13.0, Apache-2.0").
 * Tapping a library opens its web page; tapping this project or the original project shows the
 * license text.
 */
public final class LicensesActivity extends ThemedActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UiKit.applyEdgeToEdge(this, palette);
        LicensesScreen.setLicensesContent(this);
    }
}
