// File: DownloadEngine.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Sora's own download engine - pause / resume (HTTP Range), retry, cancel, saved list.
//              Files are downloaded to a private ".part" file, then published to the public Downloads folder.

package com.sora.browser.util

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap

private class HttpFailure(val code: Int) : IOException("HTTP $code")

object DownloadEngine {
    private const val PREFS = "sora_downloads"

    /** Sub-folder inside the public Downloads folder where every file is saved (created automatically). */
    private const val FOLDER = "Sora"

    private const val KEY_WIFI = "wifi_only"
    private const val KEY_TYPE = "by_type"
    private const val KEY_MAX = "max_parallel"
    private const val MAX_AUTO_RETRIES = 6

    private lateinit var app: Context
    private var ready = false
    private var nextId = 1L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<Long, Job>()
    private val state = MutableStateFlow<List<DownloadItem>>(emptyList())

    /** Open socket of every running download, so pause / cancel can close it and unblock a waiting read. */
    private val conns = ConcurrentHashMap<Long, HttpURLConnection>()

    /** id -> true when the server supports HTTP Range (a paused download can be continued after reconnecting). */
    private val canResume = ConcurrentHashMap<Long, Boolean>()

    /** Downloads paused while their connection is kept open (the server can't resume them, so we must not close it). */
    private val hold = ConcurrentHashMap.newKeySet<Long>()

    /** Waiting for a free slot (shown as "Queued"), oldest first. */
    private val queue = java.util.concurrent.ConcurrentLinkedQueue<Long>()

    /** Downloads that continue by themselves when a usable network is back (connection lost / waiting for Wi-Fi). */
    private val autoResume = ConcurrentHashMap.newKeySet<Long>()

    /** Downloads the user resumed by hand: the "Wi-Fi only" rule doesn't pause them again. */
    private val wifiOverride = ConcurrentHashMap.newKeySet<Long>()

    private val retries = ConcurrentHashMap<Long, Int>()

    private val doneEvents = MutableSharedFlow<DownloadItem>(extraBufferCapacity = 16)

    /** Emits once for every download that just finished (used for the in-app "Download complete" toast). */
    val completed: SharedFlow<DownloadItem> = doneEvents.asSharedFlow()

    /** Newest first. Progress updates arrive about every 400 ms while something is downloading. */
    val items: StateFlow<List<DownloadItem>> = state.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (ready) return
        app = context.applicationContext
        load()
        ready = true
        watchNetwork()
    }

    // ---------- settings (kept in the same prefs file) ----------

    private fun prefs() = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun wifiOnly(context: Context): Boolean { init(context); return prefs().getBoolean(KEY_WIFI, false) }

    fun setWifiOnly(context: Context, on: Boolean) {
        init(context)
        prefs().edit().putBoolean(KEY_WIFI, on).apply()
        onNetworkChanged()
    }

    /** true = files go to Download/Sora/<Images|Video|APK|...> instead of Download/Sora. */
    fun byType(context: Context): Boolean { init(context); return prefs().getBoolean(KEY_TYPE, false) }

    fun setByType(context: Context, on: Boolean) { init(context); prefs().edit().putBoolean(KEY_TYPE, on).apply() }

    fun maxParallel(context: Context): Int { init(context); return maxParallelNow() }

    fun setMaxParallel(context: Context, n: Int) {
        init(context)
        prefs().edit().putInt(KEY_MAX, n.coerceIn(1, 10)).apply()
        drainQueue()
    }

    private fun maxParallelNow(): Int = prefs().getInt(KEY_MAX, 3).coerceIn(1, 10)

    // ---------- network (auto-retry + Wi-Fi only) ----------

    private fun connectivity() = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private fun hasNetwork(): Boolean = runCatching {
        val cm = connectivity()
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)

    /** "Wi-Fi only" is on and the current network is metered (mobile data). */
    private fun wifiBlocked(): Boolean =
        prefs().getBoolean(KEY_WIFI, false) && runCatching { connectivity().isActiveNetworkMetered }.getOrDefault(false)

    private fun watchNetwork() {
        runCatching {
            connectivity().registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { onNetworkChanged() }
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { onNetworkChanged() }
            })
        }
    }

    private fun onNetworkChanged() {
        if (!ready) return
        scope.launch {
            if (wifiBlocked()) {
                // mobile data while "Wi-Fi only" is on: stop what runs and wait for Wi-Fi
                state.value.filter { it.running && it.id !in wifiOverride }.forEach {
                    autoResume.add(it.id)
                    pauseInternal(it.id, "Waiting for Wi-Fi")
                }
            } else if (hasNetwork()) {
                autoResume.toList().forEach { id ->
                    autoResume.remove(id)
                    val item = get(id)
                    if (item != null && !item.running && !item.finished) {
                        val tries = (retries[id] ?: 0) + 1
                        retries[id] = tries
                        if (tries <= MAX_AUTO_RETRIES) startOrQueue(id)
                    }
                }
            }
        }
    }

    fun get(id: Long): DownloadItem? = state.value.firstOrNull { it.id == id }

    // ---------- public actions ----------

    /** Starts a new download. Returns null when the link can't be downloaded (not http/https). */
    fun start(context: Context, url: String, userAgent: String, cookie: String, mime: String, name: String): DownloadItem? {
        init(context)
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return null
        val wait = wifiBlocked()
        val full = state.value.count { it.running } >= maxParallelNow()
        val item = synchronized(this) {
            DownloadItem(
                id = nextId++,
                url = url,
                name = name,
                size = 0,
                done = 0,
                status = if (wait || full) DownloadStatus.PAUSED else DownloadStatus.RUNNING,
                error = if (wait) "Waiting for Wi-Fi" else if (full) "Queued" else "",
                time = System.currentTimeMillis(),
                mime = mime,
                userAgent = userAgent,
                cookie = cookie
            )
        }
        state.update { listOf(item) + it }
        save()
        when {
            wait -> autoResume.add(item.id)
            full -> queue.add(item.id)
            else -> launchJob(item.id)
        }
        return item
    }

    fun pause(context: Context, id: Long) {
        init(context)
        autoResume.remove(id)
        queue.remove(id)
        val item = get(id) ?: return
        if (item.paused && item.error.isNotEmpty()) change(id, persist = true) { it.copy(error = "") }
        pauseInternal(id, "")
    }

    private fun pauseInternal(id: Long, reason: String) {
        val item = get(id) ?: return
        if (!item.running) return
        val job = jobs[id]
        if (canResume[id] == false && job?.isActive == true) {
            // The server can't continue a partial file, so keep the connection open and simply stop reading.
            hold.add(id)
            change(id, persist = true) { it.copy(status = DownloadStatus.PAUSED, speed = 0, error = reason) }
            drainQueue()
            return
        }
        stopJob(id)
        change(id, persist = true) { it.copy(status = DownloadStatus.PAUSED, speed = 0, error = reason) }
        // once the old worker has really stopped, store the exact number of bytes on disk
        scope.launch {
            job?.join()
            change(id, persist = true) { if (it.paused) it.copy(done = partFile(id).length()) else it }
        }
        drainQueue()
    }

    /** Resume a paused download, or retry a failed one (continues from the bytes already saved). */
    fun resume(context: Context, id: Long) {
        init(context)
        val item = get(id) ?: return
        if (item.running || item.finished) return
        autoResume.remove(id)
        queue.remove(id)
        retries.remove(id)
        wifiOverride.add(id)
        startOrQueue(id)
    }

    /** Starts [id] now, or puts it in the queue when all slots are busy. */
    private fun startOrQueue(id: Long) {
        val item = get(id) ?: return
        if (item.running || item.finished) return
        if (wifiBlocked() && id !in wifiOverride) {
            autoResume.add(id)
            change(id) { it.copy(status = DownloadStatus.PAUSED, error = "Waiting for Wi-Fi", speed = 0) }
            return
        }
        if (state.value.count { it.running } >= maxParallelNow()) {
            if (id !in queue) queue.add(id)
            change(id) { it.copy(status = DownloadStatus.PAUSED, error = "Queued", speed = 0) }
            return
        }
        if (id in hold && jobs[id]?.isActive == true) {
            // connection was kept open: just start reading again, nothing is downloaded twice
            change(id) { it.copy(status = DownloadStatus.RUNNING, error = "", speed = 0) }
            hold.remove(id)
            DownloadService.start(app)
            return
        }
        hold.remove(id)
        change(id) { it.copy(status = DownloadStatus.RUNNING, error = "", speed = 0) }
        launchJob(id)
    }

    /** Fills free download slots from the queue. */
    private fun drainQueue() {
        while (state.value.count { it.running } < maxParallelNow()) {
            val id = queue.poll() ?: return
            val item = get(id) ?: continue
            if (item.running || item.finished) continue
            startOrQueue(id)
        }
    }

    /** Cancels a running/paused/failed download, or deletes a finished one together with its file. */
    fun remove(context: Context, id: Long) {
        init(context)
        val item = get(id) ?: return
        val job = stopJob(id)
        hold.remove(id)
        canResume.remove(id)
        autoResume.remove(id)
        queue.remove(id)
        wifiOverride.remove(id)
        retries.remove(id)
        state.update { list -> list.filterNot { it.id == id } }
        save()
        runCatching { NotificationManagerCompat.from(app).cancel(DownloadNotifier.idFor(id)) }
        scope.launch {
            job?.join()
            runCatching { partFile(id).delete() }
            deleteFinished(item)
            // a late progress update must not bring the notification back
            runCatching { NotificationManagerCompat.from(app).cancel(DownloadNotifier.idFor(id)) }
        }
        drainQueue()
    }

    /** Renames a finished download (and its file). Returns false when it couldn't be renamed. */
    fun rename(context: Context, id: Long, newName: String): Boolean {
        init(context)
        val item = get(id) ?: return false
        if (!item.finished || item.location.isBlank()) return false
        var clean = newName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        if (clean.isBlank()) return false
        val oldExt = item.name.substringAfterLast('.', "")
        if (oldExt.isNotEmpty() && !clean.contains('.')) clean = "$clean.$oldExt"
        val newLocation: String = runCatching {
            if (item.location.startsWith("content:")) {
                val values = ContentValues().apply { put(MediaStore.Downloads.DISPLAY_NAME, clean) }
                if (app.contentResolver.update(Uri.parse(item.location), values, null, null) > 0) item.location else null
            } else {
                val from = File(item.location)
                val to = File(from.parentFile, clean)
                if (!to.exists() && from.renameTo(to)) to.path else null
            }
        }.getOrNull() ?: return false
        change(id, persist = true) { it.copy(name = clean, location = newLocation) }
        return true
    }

    fun removeAll(context: Context, ids: Collection<Long>) = ids.forEach { remove(context, it) }

    // ---------- worker ----------

    /** Cancels the worker of [id] and closes its socket. Returns the old job so callers can wait for it to end. */
    private fun stopJob(id: Long): Job? {
        val job = jobs.remove(id)
        job?.cancel()
        conns.remove(id)?.let { c -> scope.launch { runCatching { c.disconnect() } } }
        return job
    }

    private fun launchJob(id: Long) {
        val old = stopJob(id)
        // the new worker starts only after the old one is completely finished, so two workers never write the same file
        jobs[id] = scope.launch {
            old?.join()
            run(id)
        }
        DownloadService.start(app)
    }

    private suspend fun run(id: Long) {
        val item = get(id) ?: return
        val job = currentCoroutineContext().job
        val part = partFile(id)
        // active transfer time: what was already counted before a pause/retry + this run
        val baseElapsed = item.elapsedMs
        val runStart = SystemClock.elapsedRealtime()
        var conn: HttpURLConnection? = null
        try {
            part.parentFile?.mkdirs()
            var offset = if (part.exists()) part.length() else 0L
            change(id) { it.copy(status = DownloadStatus.RUNNING, error = "", done = offset, speed = 0) }

            conn = connect(item, offset)
            var code = conn.responseCode
            if (code == 416) {
                // Range not satisfiable: either everything is already here, or the partial file is useless.
                conn.disconnect()
                if (offset > 0 && item.size == offset) {
                    finish(id, part, baseElapsed)
                    return
                }
                part.delete()
                offset = 0
                conn = connect(item, 0)
                code = conn.responseCode
            }
            if (code !in 200..299) throw HttpFailure(code)
            if (code == 200 && offset > 0) {
                // the server ignored Range: start again from zero
                part.delete()
                offset = 0
            }

            val live: HttpURLConnection = conn
            conns[id] = live
            job.ensureActive()
            canResume[id] = code == 206 || live.getHeaderField("Accept-Ranges")?.contains("bytes", true) == true
            val length = live.contentLengthLong
            val total = when {
                code == 206 -> live.getHeaderField("Content-Range")?.substringAfter('/')?.toLongOrNull()
                    ?: if (length > 0) offset + length else 0L
                length > 0 -> length
                else -> 0L
            }
            change(id) { it.copy(size = total, done = offset) }

            // pause / cancel closes the socket so a blocked read ends at once
            val handle = job.invokeOnCompletion { if (it != null) runCatching { live.disconnect() } }

            val buffer = ByteArray(64 * 1024)
            var done = offset
            var tickAt = SystemClock.elapsedRealtime()
            var tickBytes = done
            var speed = 0L
            var pausedTotal = 0L
            live.inputStream.use { input ->
                FileOutputStream(part, offset > 0).use { out ->
                    while (true) {
                        job.ensureActive()
                        if (id in hold) {
                            // paused, connection stays open: wait here without reading
                            val holdStart = SystemClock.elapsedRealtime()
                            val savedDone = done
                            change(id, persist = true) {
                                it.copy(done = savedDone, speed = 0, elapsedMs = baseElapsed + (holdStart - runStart) - pausedTotal)
                            }
                            while (id in hold) {
                                job.ensureActive()
                                delay(150)
                            }
                            val back = SystemClock.elapsedRealtime()
                            pausedTotal += back - holdStart
                            tickAt = back
                            tickBytes = done
                            speed = 0L
                        }
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        val now = SystemClock.elapsedRealtime()
                        if (now - tickAt >= 400) {
                            val instant = (done - tickBytes) * 1000 / (now - tickAt)
                            speed = if (speed == 0L) instant else (speed * 6 + instant * 4) / 10
                            tickAt = now
                            tickBytes = done
                            val shownDone = done
                            val shownSpeed = speed
                            val shownElapsed = baseElapsed + (now - runStart) - pausedTotal
                            change(id) { if (it.running) it.copy(done = shownDone, speed = shownSpeed, elapsedMs = shownElapsed) else it }
                        }
                    }
                }
            }
            handle.dispose()
            job.ensureActive()
            if (total > 0 && part.length() != total) throw IOException("Connection lost")
            finish(id, part, baseElapsed + (SystemClock.elapsedRealtime() - runStart) - pausedTotal)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // pause/cancel also ends up here (the socket was closed on purpose): state is already set
            if (!job.isActive) return
            val saved = runCatching { part.length() }.getOrDefault(0L)
            val reason = describe(e)
            change(id, persist = true) {
                it.copy(
                    status = DownloadStatus.FAILED, error = reason, speed = 0, done = saved,
                    elapsedMs = baseElapsed + (SystemClock.elapsedRealtime() - runStart)
                )
            }
            // network problems retry by themselves as soon as a connection is back
            if (reason == "Connection lost") autoResume.add(id)
            drainQueue()
        } finally {
            conn?.let { conns.remove(id, it) }
            if (get(id)?.paused != true || jobs[id] == null) hold.remove(id)
            runCatching { conn?.disconnect() }
        }
    }

    private fun connect(item: DownloadItem, offset: Long): HttpURLConnection {
        var target = item.url
        val originalHost = URL(item.url).host
        repeat(8) {
            val c = URL(target).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 20_000
            c.readTimeout = 20_000
            if (item.userAgent.isNotBlank()) c.setRequestProperty("User-Agent", item.userAgent)
            // the login cookie only goes to the site the user was on, not to redirect targets
            if (item.cookie.isNotBlank() && URL(target).host == originalHost) c.setRequestProperty("Cookie", item.cookie)
            c.setRequestProperty("Accept-Encoding", "identity")
            if (offset > 0) c.setRequestProperty("Range", "bytes=$offset-")
            val code = c.responseCode
            if (code in 301..303 || code == 307 || code == 308) {
                val location = c.getHeaderField("Location")
                c.disconnect()
                if (location.isNullOrBlank()) throw IOException("Bad redirect")
                target = URL(URL(target), location).toString()
            } else {
                return c
            }
        }
        throw IOException("Too many redirects")
    }

    private fun describe(e: Exception): String = when {
        e is HttpFailure -> when (e.code) {
            404, 410 -> "File not found"
            401, 403 -> "Access denied"
            else -> "Server error ${e.code}"
        }
        e is UnknownHostException || e is SocketTimeoutException || e is ConnectException -> "Connection lost"
        e.message?.contains("ENOSPC") == true -> "Not enough storage"
        else -> "Connection lost"
    }

    // ---------- saving ----------

    private fun finish(id: Long, part: File, elapsed: Long = -1L) {
        val item = get(id) ?: return
        val location = try {
            publish(item, part)
        } catch (e: Exception) {
            change(id, persist = true) { it.copy(status = DownloadStatus.FAILED, error = "Couldn't save the file", speed = 0) }
            return
        }
        val length = part.length()
        part.delete()
        if (get(id) == null) {
            // cancelled while the file was being copied
            deleteFinished(item.copy(location = location))
            return
        }
        change(id, persist = true) {
            it.copy(
                status = DownloadStatus.DONE, size = length, done = length, location = location,
                time = System.currentTimeMillis(), speed = 0, error = "",
                elapsedMs = if (elapsed >= 0) elapsed else it.elapsedMs
            )
        }
        retries.remove(id)
        autoResume.remove(id)
        wifiOverride.remove(id)
        get(id)?.let { doneEvents.tryEmit(it) }
        drainQueue()
    }

    private fun publish(item: DownloadItem, part: File): String {
        val mime = item.mime.ifBlank { "application/octet-stream" }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = app.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, item.name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + folderFor(item))
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw IOException("Can't create file")
            try {
                val out = resolver.openOutputStream(uri) ?: throw IOException("Can't open file")
                out.use { o -> part.inputStream().use { it.copyTo(o, 64 * 1024) } }
                resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
            return uri.toString()
        }
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), folderFor(item))
        dir.mkdirs()
        val target = uniqueFile(dir, item.name)
        part.copyTo(target)
        MediaScannerConnection.scanFile(app, arrayOf(target.path), arrayOf(mime), null)
        return target.path
    }

    /** "Sora", or "Sora/Images", "Sora/APK"... when "organise by type" is on. */
    private fun folderFor(item: DownloadItem): String {
        if (!prefs().getBoolean(KEY_TYPE, false)) return FOLDER
        val sub = when (item.kind) {
            DownloadKind.APK -> "APK"
            DownloadKind.ARCHIVES -> "Archives"
            DownloadKind.DOCUMENTS -> "Documents"
            DownloadKind.IMAGES -> "Images"
            DownloadKind.VIDEO -> "Video"
            DownloadKind.AUDIO -> "Audio"
            DownloadKind.OTHER -> "Other"
        }
        return "$FOLDER/$sub"
    }

    private fun uniqueFile(dir: File, name: String): File {
        var file = File(dir, name)
        if (!file.exists()) return file
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        var n = 1
        while (file.exists()) file = File(dir, "$base ($n)$ext").also { n++ }
        return file
    }

    private fun deleteFinished(item: DownloadItem) {
        if (item.location.isBlank()) return
        runCatching {
            if (item.location.startsWith("content:")) app.contentResolver.delete(Uri.parse(item.location), null, null)
            else File(item.location).delete()
        }
    }

    private fun partFile(id: Long): File =
        File(app.getExternalFilesDir("parts") ?: File(app.filesDir, "parts"), "$id.part")

    // ---------- state + persistence ----------

    private fun change(id: Long, persist: Boolean = false, f: (DownloadItem) -> DownloadItem) {
        state.update { list -> list.map { if (it.id == id) f(it) else it } }
        if (persist) save()
    }

    @Synchronized
    private fun save() {
        val array = JSONArray()
        state.value.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id).put("url", it.url).put("name", it.name).put("size", it.size)
                    .put("done", it.done).put("status", it.status.name).put("time", it.time)
                    .put("mime", it.mime).put("location", it.location).put("error", it.error)
                    .put("ua", it.userAgent).put("cookie", it.cookie).put("elapsed", it.elapsedMs)
            )
        }
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("list", array.toString())
            .putLong("next", nextId)
            .apply()
    }

    private fun load() {
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        nextId = prefs.getLong("next", 1L)
        val list = runCatching {
            val array = JSONArray(prefs.getString("list", "[]"))
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                val saved = runCatching { DownloadStatus.valueOf(o.getString("status")) }.getOrDefault(DownloadStatus.FAILED)
                val id = o.getLong("id")
                // the app was closed while this one was running: it can be resumed from the saved bytes
                val status = if (saved == DownloadStatus.RUNNING) DownloadStatus.PAUSED else saved
                DownloadItem(
                    id = id,
                    url = o.getString("url"),
                    name = o.getString("name"),
                    size = o.optLong("size"),
                    done = if (status == DownloadStatus.PAUSED) partFile(id).length() else o.optLong("done"),
                    status = status,
                    time = o.optLong("time"),
                    mime = o.optString("mime"),
                    location = o.optString("location"),
                    error = o.optString("error"),
                    userAgent = o.optString("ua"),
                    cookie = o.optString("cookie"),
                    elapsedMs = o.optLong("elapsed")
                )
            }
        }.getOrDefault(emptyList())
        state.value = list.sortedByDescending { it.time }
    }
}
