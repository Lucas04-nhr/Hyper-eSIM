// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

@file:JvmName("UpdatePrompt")

package io.github.local.esimh4probe

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import io.github.local.esimh4ui.AppMiuixTheme
import androidx.compose.ui.window.Dialog
import java.util.function.Supplier
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Offers an update. [download] starts it and returns its progress, which the dialog then shows, or
 * null when it could not start. Closing the dialog keeps the download running.
 */
fun show(
    activity: Activity,
    title: String,
    details: String,
    changelog: List<Changelog.Section>,
    download: Supplier<UpdateProgress?>,
) {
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
    // An update can be downloading already when the dialog opens
    val progress = mutableStateOf(UpdateProgress.current)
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
                    val running = progress.value
                    if (running != null) DownloadProgress(activity, running, dismiss)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextButton(
                            text = activity.getString(android.R.string.cancel),
                            onClick = {
                                dismiss()
                                if (running != null) UpdateChecker.cancel(activity, running)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = activity.getString(if (running != null) R.string.update_background else actionLabel),
                            onClick = {
                                if (running == null) progress.value = download.get()
                                if (running != null || progress.value == null) dismiss()
                            },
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

/** The bar with the sizes above it; calls [onFinished] when the download ended. */
@Composable
private fun DownloadProgress(activity: Activity, progress: UpdateProgress, onFinished: () -> Unit) {
    if (progress.downloadId >= 0) {
        LaunchedEffect(progress) {
            val outcome = progress.follow(activity)
            val message = when {
                outcome.path != null -> activity.getString(R.string.update_download_saved, outcome.path)
                outcome.reason != null -> activity.getString(R.string.update_failed, outcome.reason)
                else -> activity.getString(R.string.update_cancelled)
            }
            Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
            onFinished()
        }
    } else {
        // The service shows its own messages
        LaunchedEffect(progress.finished) { if (progress.finished) onFinished() }
    }
    val status = progress.status
    val known = status.total > 0
    val fraction by animateFloatAsState(
        targetValue = if (known) (status.received.toFloat() / status.total).coerceIn(0f, 1f) else 0f,
        label = "updateDownload",
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = activity.getString(if (status.paused) R.string.update_paused else R.string.update_download_started),
                modifier = Modifier.weight(1f),
                fontSize = 14.sp,
            )
            val received = Formatter.formatShortFileSize(activity, status.received)
            Text(
                text = if (known) received + " / " + Formatter.formatShortFileSize(activity, status.total) else received,
                fontSize = 14.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        // Without a known size the bar runs without an end; while paused it stands still
        val shown: Float? = if (known || status.paused) fraction else null
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), progress = shown)
    }
}
