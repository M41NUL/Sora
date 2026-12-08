// File: DownloadService.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Keeps downloads alive in the background and shows their notifications
//              (Pause / Resume / Cancel / Open / Share / Delete / Retry buttons)

package com.sora.browser.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.sora.browser.MainActivity
import com.sora.browser.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

object DownloadNotifier {
    const val CH_PROGRESS = "downloads_progress"
    const val CH_DONE = "downloads_done"
    const val ACTION_PAUSE = "com.sora.browser.download.PAUSE"
    const val ACTION_RESUME = "com.sora.browser.download.RESUME"
    const val ACTION_CANCEL = "com.sora.browser.download.CANCEL"
    const val ACTION_DELETE = "com.sora.browser.download.DELETE"
    const val EXTRA_ID = "download_id"
    const val EXTRA_OPEN_DOWNLOADS = "open_downloads"
    const val GENERIC_ID = 999

    private const val ORANGE = 0xFFFF7A1A.toInt()
    private val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    fun idFor(id: Long): Int = 1000 + (id % 100000).toInt()

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CH_PROGRESS, "Downloads in progress", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Progress of files being downloaded"
                setShowBadge(false)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CH_DONE, "Download results", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Shown when a download finishes or fails"
            }
        )
    }

    fun generic(context: Context): Notification =
        NotificationCompat.Builder(context, CH_PROGRESS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setColor(ORANGE)
            .setContentTitle("Sora downloads")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

    private fun broadcast(context: Context, action: String, id: Long, kind: Int): PendingIntent {
        val intent = Intent(context, DownloadActionReceiver::class.java)
            .setAction(action)
            .putExtra(EXTRA_ID, id)
        return PendingIntent.getBroadcast(context, idFor(id) * 10 + kind, intent, FLAGS)
    }

    private fun activity(context: Context, intent: Intent, id: Long, kind: Int): PendingIntent =
        PendingIntent.getActivity(context, idFor(id) * 10 + kind, intent, FLAGS)

    private fun downloadsPage(context: Context, id: Long): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_OPEN_DOWNLOADS, true)
        return activity(context, intent, id, 0)
    }

    fun build(context: Context, item: DownloadItem): Notification {
        val sizeText = Downloads.sizeText(item.size)
        val progressText = buildString {
            append("${item.percent}%")
            if (item.size > 0) append("  •  ${Downloads.sizeText(item.done)} of $sizeText")
        }
        val builder = NotificationCompat.Builder(context, if (item.active) CH_PROGRESS else CH_DONE)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setColor(ORANGE)
            .setContentTitle(item.name)
            .setOnlyAlertOnce(true)
            .setOngoing(item.running)
            .setAutoCancel(!item.active)
            .setContentIntent(downloadsPage(context, item.id))

        when (item.status) {
            DownloadStatus.RUNNING -> {
                val speed = Downloads.speedText(item.speed)
                builder
                    .setSubText("Downloading")
                    .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                    .setContentText(
                        if (item.size > 0) progressText + (if (speed.isNotEmpty()) "  •  $speed" else "")
                        else "Downloading…" + (if (speed.isNotEmpty()) "  •  $speed" else "")
                    )
                    .setProgress(100, item.percent, item.size <= 0)
                    .addAction(0, "Pause", broadcast(context, ACTION_PAUSE, item.id, 1))
                    .addAction(0, "Cancel", broadcast(context, ACTION_CANCEL, item.id, 2))
            }
            DownloadStatus.PAUSED -> {
                builder
                    .setSubText("Paused")
                    .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                    .setContentText(if (item.size > 0) "$progressText  •  Paused" else "Paused")
                    .setProgress(100, item.percent, false)
                    .addAction(0, "Resume", broadcast(context, ACTION_RESUME, item.id, 3))
                    .addAction(0, "Cancel", broadcast(context, ACTION_CANCEL, item.id, 2))
            }
            DownloadStatus.DONE -> {
                builder
                    .setSubText("Download complete")
                    .setCategory(NotificationCompat.CATEGORY_STATUS)
                    .setContentText(if (sizeText.isNotEmpty()) "$sizeText  •  Tap to open Downloads" else "Tap to open Downloads")
                Downloads.openIntent(context, item)?.let {
                    builder.addAction(0, "Open", activity(context, it, item.id, 4))
                }
                Downloads.shareIntent(context, item)?.let {
                    builder.addAction(0, "Share", activity(context, it, item.id, 5))
                }
                builder.addAction(0, "Delete", broadcast(context, ACTION_DELETE, item.id, 6))
            }
            DownloadStatus.FAILED -> {
                builder
                    .setSubText("Download failed")
                    .setCategory(NotificationCompat.CATEGORY_ERROR)
                    .setContentText(item.error.ifBlank { "Connection lost" } + (if (sizeText.isNotEmpty()) "  •  $sizeText" else ""))
                    .addAction(0, "Retry", broadcast(context, ACTION_RESUME, item.id, 3))
                    .addAction(0, "Delete", broadcast(context, ACTION_DELETE, item.id, 6))
            }
        }
        return builder.build()
    }
}

/** Handles the notification buttons that don't open a screen. */
class DownloadActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(DownloadNotifier.EXTRA_ID, -1L)
        if (id < 0) return
        when (intent.action) {
            DownloadNotifier.ACTION_PAUSE -> DownloadEngine.pause(context, id)
            DownloadNotifier.ACTION_RESUME -> DownloadEngine.resume(context, id)
            DownloadNotifier.ACTION_CANCEL, DownloadNotifier.ACTION_DELETE -> DownloadEngine.remove(context, id)
        }
    }
}

class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collector: Job? = null

    /** The download whose notification currently holds the foreground slot. */
    private var foregroundId = -1L
    private var genericShown = false
    private var lastStartId = 0

    /** Last time and state signature each followed download was shown, so the bar isn't redrawn needlessly. */
    private val lastPost = HashMap<Long, Long>()
    private val lastState = HashMap<Long, String>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        DownloadEngine.init(this)
        DownloadNotifier.createChannels(this)
        val first = DownloadEngine.items.value.filter { it.running }.minByOrNull { it.id }
        // startForegroundService() must always be followed by startForeground()
        enterForeground(
            id = first?.let { DownloadNotifier.idFor(it.id) } ?: DownloadNotifier.GENERIC_ID,
            notification = first?.let { DownloadNotifier.build(this, it) } ?: DownloadNotifier.generic(this)
        )
        foregroundId = first?.id ?: -1L
        genericShown = first == null
        lastStartId = startId
        if (collector == null) {
            collector = scope.launch { DownloadEngine.items.collect { render(it) } }
        } else {
            render(DownloadEngine.items.value)
        }
        return START_NOT_STICKY
    }

    private fun enterForeground(id: Int, notification: Notification) {
        runCatching {
            ServiceCompat.startForeground(this, id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        }
    }

    private fun render(list: List<DownloadItem>) {
        val running = list.filter { it.running }
        val byId = list.associateBy { it.id }

        // The download that holds the foreground notification was cancelled: a foreground notification can't be
        // dismissed with cancel(), so release it with REMOVE first - otherwise it would stay in the shade.
        if (foregroundId != -1L && byId[foregroundId] == null) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            runCatching { NotificationManagerCompat.from(this).cancel(DownloadNotifier.idFor(foregroundId)) }
            foregroundId = -1L
            genericShown = false
        }

        // follow every download that runs while this service is alive
        running.forEach { if (it.id !in lastState) lastState[it.id] = "" }

        val nextForeground = running.minByOrNull { it.id }
        if (nextForeground == null) {
            if (genericShown) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                genericShown = false
            } else if (foregroundId != -1L || lastState.isNotEmpty()) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            }
            foregroundId = -1L
        } else if (nextForeground.id != foregroundId) {
            // hand the foreground slot over; the old notification stays and gets its final state below
            if (foregroundId != -1L) ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            else if (genericShown) ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            genericShown = false
            enterForeground(DownloadNotifier.idFor(nextForeground.id), DownloadNotifier.build(this, nextForeground))
            foregroundId = nextForeground.id
            lastState[nextForeground.id] = signature(nextForeground)
            lastPost[nextForeground.id] = SystemClock.elapsedRealtime()
        }

        val now = SystemClock.elapsedRealtime()
        val iterator = lastState.entries.iterator()
        while (iterator.hasNext()) {
            val (id, previous) = iterator.next()
            val item = byId[id]
            if (item == null) {
                // removed (cancelled / deleted): make sure its notification is gone
                runCatching { NotificationManagerCompat.from(this).cancel(DownloadNotifier.idFor(id)) }
                lastPost.remove(id)
                iterator.remove()
                continue
            }
            val signature = signature(item)
            val statusChanged = previous.substringBefore(':') != item.status.name
            val due = now - (lastPost[id] ?: 0L) >= 900
            if (signature != previous && (statusChanged || due)) {
                post(item)
                lastPost[id] = now
                if (item.running) lastState[id] = signature else {
                    // final / paused state shown once, no need to follow it further
                    lastPost.remove(id)
                    iterator.remove()
                }
            }
        }

        if (running.isEmpty()) stopSelf(lastStartId)
    }

    private fun signature(item: DownloadItem) = "${item.status.name}:${item.percent}:${item.speed / 1024}"

    private fun post(item: DownloadItem) {
        runCatching { NotificationManagerCompat.from(this).notify(DownloadNotifier.idFor(item.id), DownloadNotifier.build(this, item)) }
    }

    /** Android 15 limits how long a data-sync service may run: pause politely instead of being killed. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        DownloadEngine.items.value.filter { it.running }.forEach { DownloadEngine.pause(this, it.id) }
        stopSelf()
    }

    override fun onDestroy() {
        collector?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java))
            }
        }
    }
}
