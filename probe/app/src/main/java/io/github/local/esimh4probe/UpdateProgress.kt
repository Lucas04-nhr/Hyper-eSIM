// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * A running update download, as the update dialog shows it. [UpdateDownloadService] reports its own
 * download here; one of the system's Download Manager has a [downloadId] and is read with [follow].
 */
class UpdateProgress(val downloadId: Long) {
    /** [total] is -1 until the size is known. */
    data class Status(val received: Long = 0, val total: Long = -1, val paused: Boolean = false)

    var status by mutableStateOf(Status())
        private set
    var finished by mutableStateOf(false)
        private set

    fun update(received: Long, total: Long, paused: Boolean) {
        status = Status(received, total, paused)
    }

    fun finish() {
        finished = true
    }

    /** How a Download Manager download ended; [path] or [reason] is set unless it was cancelled. */
    class Outcome(val path: String? = null, val reason: String? = null)

    /** Reads the state of the Download Manager until the download ends. */
    suspend fun follow(context: Context): Outcome {
        val manager = context.getSystemService(DownloadManager::class.java)
        while (true) {
            val outcome = withContext(Dispatchers.IO) { read(manager) }
            if (outcome != null) return outcome
            delay(500)
        }
    }

    private fun read(manager: DownloadManager): Outcome? {
        manager.query(DownloadManager.Query().setFilterById(downloadId))?.use { row ->
            // No row: cancelled from the notification
            if (!row.moveToFirst()) return Outcome()
            fun long(column: String) = row.getLong(row.getColumnIndexOrThrow(column))
            val state = long(DownloadManager.COLUMN_STATUS).toInt()
            update(
                long(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR),
                long(DownloadManager.COLUMN_TOTAL_SIZE_BYTES),
                state == DownloadManager.STATUS_PAUSED,
            )
            return when (state) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    val uri = row.getString(row.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)).orEmpty()
                    Outcome(path = Uri.parse(uri).path.orEmpty())
                }
                DownloadManager.STATUS_FAILED ->
                    Outcome(reason = "Download Manager " + long(DownloadManager.COLUMN_REASON))
                else -> null
            }
        }
        return Outcome(reason = "Download Manager unavailable")
    }

    companion object {
        /** The download of [UpdateDownloadService], or null when none runs. Set on the main thread. */
        @JvmStatic
        var current: UpdateProgress? = null
    }
}
