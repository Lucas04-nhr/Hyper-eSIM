// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import android.content.Intent;
import java.util.List;

/** The legal and privacy statement, opened from the About page. */
public final class LegalActivity extends InfoPageActivity {
    private final HiddenEntryGesture onboardingGesture = new HiddenEntryGesture();

    @Override
    String pageTitle() {
        return getString(R.string.legal_title);
    }

    @Override
    List<Section> load() {
        List<Section> sections = Onboarding.legal(this);
        sections.get(0).onNoteTap(this::onIndependentTap);
        return sections;
    }

    /** Internal test entry: the first-run pages with the code, without withdrawing the agreement. */
    private void onIndependentTap() {
        if (!onboardingGesture.tap(this, R.string.onboarding_test_taps_remaining, R.string.onboarding_test_opened)) return;
        startActivity(new Intent(this, OnboardingActivity.class)
                .putExtra(OnboardingActivity.EXTRA_REVIEW, true)
                .putExtra(OnboardingActivity.EXTRA_ASK_CODE, true));
    }
}
