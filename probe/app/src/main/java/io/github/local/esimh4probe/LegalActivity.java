// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import java.util.List;

/** The legal and privacy statement, opened from the About page. */
public final class LegalActivity extends InfoPageActivity {
    @Override
    String pageTitle() {
        return getString(R.string.legal_title);
    }

    @Override
    List<Section> load() {
        return Onboarding.legal(this);
    }
}
