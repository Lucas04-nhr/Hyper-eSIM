// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

@file:JvmName("UpdatePrompt")

package io.github.local.esimh4probe

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import io.github.local.esimh4ui.AppMiuixTheme
import androidx.compose.ui.window.Dialog
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

fun show(activity: Activity, title: String, details: String, changelog: List<Changelog.Section>, download: Runnable) {
    if (activity.isFinishing || activity.isDestroyed) return
    val open = {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(details)))
        } catch (_: android.content.ActivityNotFoundException) {
            Toast.makeText(activity, R.string.snack_open_link_failed, Toast.LENGTH_SHORT).show()
        }
    }
    val actionLabel = if (UpdateChecker.autoInstall(activity)) R.string.update_install else R.string.update_download
    val label = activity.getString(R.string.update_details, "GitHub")
    val parent = activity.window.decorView as ViewGroup
    val view = ComposeView(activity)
    val visible = mutableStateOf(true)
    val dismiss = {
        visible.value = false
        parent.post { parent.removeView(view) }
        Unit
    }
    view.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    view.setContent {
        val controller = androidx.compose.runtime.remember {
            top.yukonga.miuix.kmp.theme.ThemeController(
                if (io.github.local.esimh4ui.ThemeConfig.dynamicColor)
                    top.yukonga.miuix.kmp.theme.ColorSchemeMode.MonetSystem
                else top.yukonga.miuix.kmp.theme.ColorSchemeMode.System,
            )
        }
        AppMiuixTheme(controller = controller) {
            if (visible.value) {
                Dialog(onDismissRequest = dismiss) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Text(text = title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    if (changelog.isNotEmpty()) {
                        // Takes only the height that the title, link and buttons leave
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = activity.getString(R.string.update_changelog),
                                fontWeight = FontWeight.SemiBold,
                            )
                            changelog.forEach { section ->
                                Text(text = section.version, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    text = section.text,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                    Text(
                        text = label,
                        color = if (isSystemInDarkTheme()) Color(0xFF8AB4F8) else Color(0xFF1565C0),
                        textDecoration = TextDecoration.Underline,
                        textAlign = TextAlign.Left,
                        modifier = Modifier.clickable { open() },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextButton(
                            text = activity.getString(android.R.string.cancel),
                            onClick = dismiss,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = activity.getString(actionLabel),
                            onClick = { dismiss(); download.run() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
                    }
                }
            }
        }
    }
    parent.addView(view, ViewGroup.LayoutParams(0, 0))
}
