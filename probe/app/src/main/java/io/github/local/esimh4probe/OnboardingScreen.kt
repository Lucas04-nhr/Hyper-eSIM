// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

@file:JvmName("OnboardingScreen")

package io.github.local.esimh4probe

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.local.esimh4ui.AppMiuixTheme
import io.github.local.esimh4ui.MiuixCard
import io.github.local.esimh4ui.MiuixPage
import io.github.local.esimh4ui.ThemeConfig
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/** The step [OnboardingActivity] shows in the Miuix style; the activity writes it on the UI thread. */
class OnboardingState(initialStep: Int) {
    var step by mutableIntStateOf(initialStep)
}

/** The Miuix style of [OnboardingActivity]: the step's cards, with its buttons fixed below them. */
fun setOnboardingContent(activity: OnboardingActivity, state: OnboardingState) {
    activity.setContent {
        val controller = remember {
            ThemeController(if (ThemeConfig.dynamicColor) ColorSchemeMode.MonetSystem else ColorSchemeMode.System)
        }
        AppMiuixTheme(controller = controller) {
            val step = state.step
            val colors = MiuixTheme.colorScheme
            Column(Modifier.fillMaxSize().background(colors.surface)) {
                Box(Modifier.weight(1f)) {
                    // Each step starts at the top with its own scroll state
                    key(step) {
                        val sections = remember { Onboarding.sections(activity, step) }
                        MiuixPage(
                            title = Onboarding.title(activity, step),
                            onBack = if (step > Onboarding.STEP_WELCOME) ({ activity.previous() }) else null,
                        ) {
                            sections.forEachIndexed { index, section ->
                                item(key = "title$index") { SmallTitle(text = section.title) }
                                item(key = "card$index") {
                                    MiuixCard {
                                        Text(
                                            text = section.note,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                            color = colors.onSurfaceVariantSummary,
                                            fontSize = 14.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                ) {
                    Button(
                        onClick = { activity.next() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(text = stringResource(OnboardingActivity.nextLabel(step)), color = colors.onPrimary)
                    }
                    if (step == Onboarding.STEP_LEGAL) {
                        TextButton(
                            text = stringResource(R.string.onboarding_decline),
                            onClick = { activity.decline() },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }
}
