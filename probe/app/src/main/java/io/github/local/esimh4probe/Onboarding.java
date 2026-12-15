// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import android.content.Context;
import io.github.local.esimh4probe.InfoPageActivity.Section;
import java.util.ArrayList;
import java.util.List;

/**
 * The first-run pages: what they say and whether the user agreed to the legal and privacy
 * statement. {@link MainActivity} opens {@link OnboardingActivity} until then, so the app makes no
 * network request before. The module's hooks do not depend on this.
 */
final class Onboarding {
    /** The wizard's start page. */
    static final int STEP_START = 0;
    static final int STEP_WELCOME = 1;
    static final int STEP_LEGAL = 2;
    static final int STEP_SETUP = 3;
    /** The wizard's finish page. */
    static final int STEP_DONE = 4;

    /** Raise it when the statement changes in a way users have to agree to again. */
    private static final int STATEMENT_VERSION = 1;
    private static final String PREFS = "onboarding";
    private static final String KEY_ACCEPTED_VERSION = "accepted_statement_version";

    private Onboarding() {}

    static boolean isAccepted(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(KEY_ACCEPTED_VERSION, 0) >= STATEMENT_VERSION;
    }

    static void accept(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_ACCEPTED_VERSION, STATEMENT_VERSION).apply();
    }

    static String title(Context context, int step) {
        return context.getString(step == STEP_LEGAL ? R.string.legal_title
                : step == STEP_SETUP ? R.string.onboarding_setup_title : R.string.onboarding_welcome_title);
    }

    /** The cards of the welcome and setup steps. */
    static List<Section> sections(Context context, int step) {
        if (step == STEP_SETUP) {
            return List.of(
                    section(context, R.string.onboarding_flash_title, R.string.onboarding_flash_text),
                    section(context, R.string.onboarding_scope_title, R.string.onboarding_scope_text),
                    section(context, R.string.onboarding_enable_title, R.string.onboarding_enable_text));
        }
        return List.of(
                section(context, R.string.onboarding_about_title, R.string.onboarding_about_text),
                section(context, R.string.onboarding_need_title, R.string.onboarding_need_text),
                section(context, R.string.onboarding_original_title, R.string.onboarding_original_text));
    }

    /** The legal and privacy statement; the About page shows it too ({@link LegalActivity}). */
    static List<Section> legal(Context context) {
        List<Section> sections = new ArrayList<>(legalBeforeCode(context));
        sections.addAll(legalAfterCode(context));
        return sections;
    }

    /** The statement up to the network section; the first-run page shows the code after it. */
    static List<Section> legalBeforeCode(Context context) {
        return List.of(
                section(context, R.string.legal_independent_title, R.string.legal_independent_text),
                section(context, R.string.legal_risk_title, R.string.legal_risk_text),
                section(context, R.string.legal_lpa_title, R.string.legal_lpa_text),
                section(context, R.string.legal_license_title, R.string.legal_license_text),
                section(context, R.string.privacy_device_title, R.string.privacy_device_text),
                section(context, R.string.privacy_network_title, R.string.privacy_network_text));
    }

    /** The rest of the statement, from the permissions section on. */
    static List<Section> legalAfterCode(Context context) {
        return List.of(
                section(context, R.string.privacy_permissions_title, R.string.privacy_permissions_text),
                section(context, R.string.privacy_contact_title, R.string.privacy_contact_text));
    }

    private static Section section(Context context, int title, int text) {
        return new Section(context.getString(title)).note(context.getString(text));
    }
}
