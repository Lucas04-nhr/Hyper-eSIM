// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

@file:JvmName("InfoPageScreen")

package io.github.local.esimh4probe

import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.local.esimh4ui.AppMiuixTheme
import io.github.local.esimh4ui.MiuixCard
import io.github.local.esimh4ui.MiuixInfoLine
import io.github.local.esimh4ui.MiuixPage
import io.github.local.esimh4ui.ThemeConfig
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/** What an [InfoPageActivity] shows; the activity writes it on the UI thread. */
class InfoPageState {
    /** Null until the page has been read for the first time. */
    var sections by mutableStateOf<List<InfoPageActivity.Section>?>(null)
    var refreshing by mutableStateOf(false)
}

/** The page of every [InfoPageActivity], with Miuix's pull to refresh. */
fun setInfoPageContent(activity: InfoPageActivity, state: InfoPageState) {
    activity.setContent {
        val controller = remember {
            ThemeController(if (ThemeConfig.dynamicColor) ColorSchemeMode.MonetSystem else ColorSchemeMode.System)
        }
        AppMiuixTheme(controller = controller) {
            val haptic = LocalHapticFeedback.current
            val ok = Color(activity.paletteColors().success)
            val bad = Color(activity.paletteColors().error)
            val sections = state.sections
            MiuixPage(
                title = activity.pageTitle(),
                onBack = { activity.finish() },
                bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                isRefreshing = state.refreshing,
                onRefresh = { activity.refresh(true) },
            ) {
                if (sections == null) {
                    item(key = "reading") { SmallTitle(text = stringResource(R.string.info_reading)) }
                }
                sections?.forEachIndexed { index, section ->
                    item(key = "title$index") { SmallTitle(text = section.title) }
                    item(key = "card$index") {
                        MiuixCard {
                            section.note?.let { note ->
                                val onTap = section.onNoteTap
                                Text(
                                    text = note,
                                    modifier = (if (onTap == null) Modifier else Modifier.clickable(
                                        interactionSource = null,
                                        indication = null,
                                    ) {
                                        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                                        onTap.run()
                                    }).padding(horizontal = 16.dp, vertical = 12.dp),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    fontSize = 14.sp,
                                )
                            }
                            for (line in section.lines) {
                                MiuixInfoLine(
                                    label = line.label,
                                    value = line.value,
                                    valueColor = line.ok?.let { if (it) ok else bad },
                                    mono = line.mono,
                                    onClickLabel = line.tapLabel,
                                    onClick = line.onTap?.let { onTap ->
                                        {
                                            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                                            onTap.run()
                                        }
                                    },
                                )
                            }
                            for (action in section.actions) {
                                TextButton(
                                    text = action.label,
                                    onClick = { action.onClick.run() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    colors = if (action.primary) ButtonDefaults.textButtonColorsPrimary() else ButtonDefaults.textButtonColors(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
