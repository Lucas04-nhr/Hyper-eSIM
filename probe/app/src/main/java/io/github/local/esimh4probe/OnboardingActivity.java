// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import io.github.local.esimh4ui.Scaffold;
import io.github.local.esimh4ui.ThemedActivity;
import io.github.local.esimh4ui.UiKit;

/**
 * First-run pages: welcome, legal and privacy statement, setup steps (see {@link Onboarding}).
 * The Miuix style shows the Compose page ({@code OnboardingScreen.kt}), the Material 3 style the
 * View page below. Declining closes the app; agreeing is saved before the setup steps are shown.
 */
public final class OnboardingActivity extends ThemedActivity {
    private static final String STATE_STEP = "step";

    private int step;
    /** Miuix style only. */
    private OnboardingState composeState;
    /** Material 3 style only; rebuilt for each step. */
    private Scaffold scaffold;
    private final OnBackPressedCallback backToPrevious = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            previous();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        step = savedInstanceState != null ? savedInstanceState.getInt(STATE_STEP) : Onboarding.STEP_WELCOME;
        getOnBackPressedDispatcher().addCallback(this, backToPrevious);
        if (UiKit.isMiuix()) {
            composeState = new OnboardingState(step);
            UiKit.applyEdgeToEdge(this, palette);
            OnboardingScreen.setOnboardingContent(this, composeState);
        }
        showStep(step);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_STEP, step);
    }

    @Override
    protected void onDestroy() {
        if (scaffold != null) scaffold.release();
        super.onDestroy();
    }

    void previous() {
        if (step > Onboarding.STEP_WELCOME) showStep(step - 1);
    }

    /** The main button: continue, agree, or open the app. */
    void next() {
        if (step == Onboarding.STEP_LEGAL) Onboarding.accept(this);
        if (step < Onboarding.STEP_SETUP) {
            showStep(step + 1);
            return;
        }
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    void decline() {
        finishAndRemoveTask();
    }

    static int nextLabel(int step) {
        return step == Onboarding.STEP_LEGAL ? R.string.onboarding_agree
                : step == Onboarding.STEP_SETUP ? R.string.onboarding_open : R.string.onboarding_next;
    }

    private void showStep(int newStep) {
        step = newStep;
        backToPrevious.setEnabled(step > Onboarding.STEP_WELCOME);
        if (composeState != null) {
            composeState.setStep(step);
            return;
        }
        if (scaffold != null) scaffold.release();
        String title = Onboarding.title(this, step);
        scaffold = new Scaffold(this, palette, title, null, step > Onboarding.STEP_WELCOME);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        for (InfoPageActivity.Section section : Onboarding.sections(this, step)) {
            col.addView(UiKit.createSectionHeader(this, palette, section.title));
            LinearLayout card = UiKit.createCard(this, palette);
            TextView text = new TextView(this);
            text.setText(section.note);
            text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            text.setLineSpacing(UiKit.dpf(this, 2.5f), 1.0f);
            text.setTextColor(palette.onSurfaceVariant);
            card.addView(text);
            col.addView(card);
        }
        addButton(col, UiKit.ButtonStyle.FILLED, nextLabel(step), 24, this::next);
        if (step == Onboarding.STEP_LEGAL) {
            addButton(col, UiKit.ButtonStyle.TONAL, R.string.onboarding_decline, 10, this::decline);
        }
        scaffold.addPage(col, io.github.local.esimh4ui.R.id.ui_page_1, title);
        setContentView(scaffold.root);
        UiKit.applyEdgeToEdge(this, palette);
    }

    private void addButton(LinearLayout col, UiKit.ButtonStyle style, int label, int topMarginDp, Runnable onClick) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(this, topMarginDp);
        col.addView(UiKit.createActionButton(this, palette, style, 0, getString(label), 48, onClick), lp);
    }
}
