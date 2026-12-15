// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import android.os.Bundle;
import androidx.activity.OnBackPressedCallback;
import io.github.local.esimh4ui.AppRestart;
import io.github.local.esimh4ui.ThemedActivity;
import io.github.local.esimh4ui.UiKit;

/**
 * First-run pages (see {@link Onboarding}): a setup wizard like the one of a new Xiaomi phone
 * ({@code OnboardingScreen.kt}). Declining closes the app. Agreeing needs the code shown in the
 * statement and is saved before the setup steps are shown. The About page can
 * open the pages again. The last one plays the intro backwards and reloads the app. For tests,
 * {@link #EXTRA_ASK_CODE} asks for the code again although the user agreed already; the saved
 * agreement stays as it is.
 */
public final class OnboardingActivity extends ThemedActivity {
    static final String EXTRA_ASK_CODE = "ask_code";
    private static final String STATE_STEP = "step";
    private static final String STATE_CODE = "code";
    private static final String STATE_READ = "read";
    private static final String STATE_CODE_WAITED = "code_waited";
    private static final String STATE_AGREED = "agreed";

    private int step = Onboarding.STEP_START;
    /** Shown inside the statement until the user agreed. */
    private String code;
    /** The user scrolled to the end of the statement. */
    private boolean statementRead;
    /** The user typed the code on this run. */
    private boolean agreed;
    private OnboardingState composeState;
    private final OnBackPressedCallback backToPrevious = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            previous();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            step = savedInstanceState.getInt(STATE_STEP, Onboarding.STEP_START);
            code = savedInstanceState.getString(STATE_CODE);
            statementRead = savedInstanceState.getBoolean(STATE_READ);
            agreed = savedInstanceState.getBoolean(STATE_AGREED);
        }
        if (code == null) code = AgreementCode.random();
        getOnBackPressedDispatcher().addCallback(this, backToPrevious);
        composeState = new OnboardingState(step, code, savedInstanceState != null);
        composeState.setStatementRead(statementRead);
        if (savedInstanceState != null) {
            composeState.setCodeWaitedMs(savedInstanceState.getLong(STATE_CODE_WAITED));
        }
        showStep(step);
        UiKit.applyEdgeToEdge(this, palette);
        OnboardingScreen.setOnboardingContent(this, composeState);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_STEP, step);
        outState.putString(STATE_CODE, code);
        outState.putBoolean(STATE_READ, statementRead);
        outState.putLong(STATE_CODE_WAITED, composeState.getCodeWaitedMs());
        outState.putBoolean(STATE_AGREED, agreed);
    }

    void previous() {
        if (step > Onboarding.STEP_START && !composeState.getClosing()) showStep(step - 1);
    }

    /** The main button of every step; the statement goes on only after {@link #agree}. */
    void next() {
        if (step == Onboarding.STEP_LEGAL && !isAccepted()) return;
        if (step < Onboarding.STEP_DONE) {
            showStep(step + 1);
            return;
        }
        composeState.close();
    }

    /** Rebuilds the whole app with its launch animation, like a language change. */
    void openApp() {
        AppRestart.restart(this);
    }

    /** The end of the statement came into view. */
    void onStatementRead() {
        statementRead = true;
        composeState.setStatementRead(true);
    }

    /** Saves the agreement and goes on when {@code input} is the code from the statement. */
    boolean agree(CharSequence input) {
        if (step != Onboarding.STEP_LEGAL || !statementRead || !AgreementCode.matches(code, input)) return false;
        agreed = true;
        Onboarding.accept(this);
        next();
        return true;
    }

    void decline() {
        finishAndRemoveTask();
    }

    private boolean isAccepted() {
        return agreed || (!getIntent().getBooleanExtra(EXTRA_ASK_CODE, false) && Onboarding.isAccepted(this));
    }

    private void showStep(int newStep) {
        step = newStep;
        backToPrevious.setEnabled(step > Onboarding.STEP_START);
        composeState.setAccepted(isAccepted());
        composeState.moveTo(step);
    }
}
