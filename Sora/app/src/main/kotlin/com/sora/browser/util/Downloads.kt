// File: Downloads.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Download model + helpers to open / share / locate the files this browser downloaded

package com.sora.browser.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import java.io.File

enum class DownloadKind(val label: String) {
    DOCUMENTS("Documents"), ARCHIVES("Archives"), APK("APK"), IMAGES("Images"), VIDEO("Video"), AUDIO("Audio"), OTHER("Other")
}

enum class DownloadStatus { RUNNING, PAUSED, DONE, FAILED }

data class DownloadItem(
    val id: Long,
    val url: String,
    val name: String,
    /** Total size in bytes, 0 while unknown. */
    val size: Long,
    val done: Long,
    val status: DownloadStatus,
    val time: Long,
    val mime: String,
    /** Where the finished file lives: a content:// Uri (Android 10+) or an absolute path. */
    val location: String = "",
    val error: String = "",
    /** Bytes per second, only meaningful while running. */
    val speed: Long = 0,
    val userAgent: String = "",
    val cookie: String = "",
    /** Time really spent transferring (pauses not counted), in milliseconds. */
    val elapsedMs: Long = 0
) {
    val finished: Boolean get() = status == DownloadStatus.DONE
    val failed: Boolean get() = status == DownloadStatus.FAILED
    val paused: Boolean get() = status == DownloadStatus.PAUSED
    /** Actively transferring right now. */
    val running: Boolean get() = status == DownloadStatus.RUNNING
    /** Not finished and not failed: running or paused. */
    val active: Boolean get() = running || paused

    /** Estimated milliseconds left, -1 when it can't be known (not running, unknown size, no speed yet). */
    val etaMs: Long get() = if (running && size > 0 && speed > 0) (size - done).coerceAtLeast(0) * 1000 / speed else -1L

    val percent: Int get() = if (size > 0) (done * 100 / size).toInt().coerceIn(0, 100) else 0

    val kind: DownloadKind
        get() {
            val ext = name.substringAfterLast('.', "").lowercase()
            return when {
                ext in setOf("apk", "apks", "xapk") -> DownloadKind.APK
                mime.startsWith("image/") || ext in setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "svg", "heic") -> DownloadKind.IMAGES
                mime.startsWith("video/") || ext in setOf("mp4", "mkv", "webm", "avi", "mov", "3gp") -> DownloadKind.VIDEO
                mime.startsWith("audio/") || ext in setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus") -> DownloadKind.AUDIO
                ext in setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz") -> DownloadKind.ARCHIVES
                ext in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "epub", "rtf", "odt", "json", "html") -> DownloadKind.DOCUMENTS
                else -> DownloadKind.OTHER
            }
        }
}

object Downloads {
    fun authority(context: Context) = context.packageName + ".files"

    /** Uri of a finished file that other apps can read (null while not finished). */
    fun uriFor(context: Context, item: DownloadItem): Uri? {
        if (!item.finished || item.location.isBlank()) return null
        return runCatching {
            if (item.location.startsWith("content:")) Uri.parse(item.location)
            else FileProvider.getUriForFile(context, authority(context), File(item.location))
        }.getOrNull()
    }

    private fun mimeOf(item: DownloadItem): String {
        if (item.mime.isNotBlank() && item.mime != "application/octet-stream") return item.mime
        val ext = item.name.substringAfterLast('.', "").lowercase()
        return android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    }

    /** Intent that opens the file (used by the Downloads page and the notification's Open button). */
    fun openIntent(context: Context, item: DownloadItem): Intent? {
        val uri = uriFor(context, item) ?: return null
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mimeOf(item))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** Chooser intent that shares the file (used by the notification's Share button). */
    fun shareIntent(context: Context, item: DownloadItem): Intent? {
        val uri = uriFor(context, item) ?: return null
        val send = Intent(Intent.ACTION_SEND)
            .setType(mimeOf(item))
            .putExtra(Intent.EXTRA_STREAM, uri)
            .apply { clipData = ClipData.newRawUri(item.name, uri) }
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** Returns false when no app can open the file. */
    fun open(context: Context, item: DownloadItem): Boolean {
        val intent = openIntent(context, item) ?: return false
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun sizeText(bytes: Long): String {
        if (bytes <= 0) return ""
        if (bytes < 1024) return "$bytes B"
        var value = bytes / 1024.0
        val units = listOf("KB", "MB", "GB", "TB")
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) { value /= 1024; unit++ }
        return "%.1f %s".format(value, units[unit])
    }

    /** 45s  /  2m 05s  /  1h 07m */
    fun durationText(ms: Long): String {
        val s = if (ms in 1..999) 1L else (ms / 1000).coerceAtLeast(0)
        return when {
            s < 60 -> "${s}s"
            s < 3600 -> "${s / 60}m ${"%02d".format(s % 60)}s"
            else -> "${s / 3600}h ${"%02d".format((s % 3600) / 60)}m"
        }
    }

    /** "2m 05s left", "Almost done", or "" when unknown. */
    fun etaText(item: DownloadItem): String {
        val eta = item.etaMs
        return when {
            eta < 0 -> ""
            eta < 1000 -> "Almost done"
            else -> durationText(eta) + " left"
        }
    }

    fun speedText(bytesPerSecond: Long): String = if (bytesPerSecond <= 0) "" else sizeText(bytesPerSecond) + "/s"

    // ---------- file logo (APK icon / video & audio thumbnail) ----------

    private val logoCache = android.util.LruCache<Long, Bitmap>(48)
    private val noLogo: MutableSet<Long> = java.util.Collections.synchronizedSet(HashSet<Long>())

    fun cachedLogo(id: Long): Bitmap? = logoCache.get(id)

    /** App icon of a downloaded APK, or a thumbnail of a downloaded video / audio file. null when the file has no logo. Call off the main thread. */
    fun logoFor(context: Context, item: DownloadItem): Bitmap? {
        if (!item.finished || item.location.isBlank()) return null
        logoCache.get(item.id)?.let { return it }
        if (item.id in noLogo) return null
        val bmp = runCatching {
            when (item.kind) {
                DownloadKind.APK -> apkIcon(context, item)
                DownloadKind.VIDEO, DownloadKind.AUDIO -> mediaThumb(context, item)
                else -> null
            }
        }.getOrNull()
        if (bmp != null) logoCache.put(item.id, bmp) else noLogo.add(item.id)
        return bmp
    }

    private fun apkIcon(context: Context, item: DownloadItem): Bitmap? {
        val pm = context.packageManager
        var temp: File? = null
        val path: String = if (item.location.startsWith("content:")) {
            val f = File(context.cacheDir, "logo_${item.id}.apk")
            context.contentResolver.openInputStream(Uri.parse(item.location))?.use { input ->
                f.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
            } ?: return null
            temp = f
            f.path
        } else item.location
        try {
            val info = pm.getPackageArchiveInfo(path, 0) ?: return null
            val app = info.applicationInfo ?: return null
            app.sourceDir = path
            app.publicSourceDir = path
            return app.loadIcon(pm).toBitmap(128, 128)
        } finally {
            temp?.delete()
        }
    }

    private fun mediaThumb(context: Context, item: DownloadItem): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && item.location.startsWith("content:")) {
            return context.contentResolver.loadThumbnail(Uri.parse(item.location), android.util.Size(160, 160), null)
        }
        if (item.kind == DownloadKind.VIDEO && !item.location.startsWith("content:")) {
            @Suppress("DEPRECATION")
            return android.media.ThumbnailUtils.createVideoThumbnail(item.location, android.provider.MediaStore.Images.Thumbnails.MINI_KIND)
        }
        return null
    }
}
