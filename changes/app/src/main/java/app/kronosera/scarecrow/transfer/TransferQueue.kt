// Copyright (c) 2026 KRONOSERA. SPDX-License-Identifier: GPL-3.0-or-later
package app.kronosera.scarecrow.transfer

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.AtomicFile
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import app.kronosera.scarecrow.App
import app.kronosera.scarecrow.TransferService
import app.kronosera.scarecrow.database.objects.DownloadedVideoInfo
import app.kronosera.scarecrow.util.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.util.UUID
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal enum class Stage { QUEUED, RUNNING, PAUSED, INTERRUPTED, RESTART, COMPLETE, REMOVING, FAILED, WAITING_NETWORK }

internal enum class Step { DOWNLOADING, MERGING, SAVING }

@Serializable
internal data class Failure(val time: Long, val step: Step, val app: String, val engine: String, val error: String)

@Serializable
internal data class Transfer(
    val id: String, val url: String, val title: String, val order: Long,
    val options: DownloadUtil.DownloadPreferences, val direct: Boolean = false, val index: Int = 0,
    val stage: Stage = Stage.QUEUED, val percent: Int = -1, val bytes: Long = 0, val total: Long = -1,
    val output: List<String> = emptyList(), val step: Step = Step.DOWNLOADING,
    val speed: Long = -1, val eta: Long = -1, val failure: Failure? = null, val mediaType: String = "",
    val info: VideoInfo? = null,
)

internal object TransferQueue {
    private val serial = Executors.newSingleThreadExecutor()
    private val workers = Executors.newFixedThreadPool(4)
    private val slots = DownloadSlots()
    private val model = linkedMapOf<String, Transfer>()
    private val active = mutableMapOf<String, Run>()
    private val stream = MutableStateFlow<List<Transfer>>(emptyList())
    val rows = stream.asStateFlow()
    private val maximum = MutableStateFlow(2)
    val limit = maximum.asStateFlow()
    private var loaded = false
    private var starting = false
    private var foreground = false
    private val format = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    private val context get() = App.context
    private val root get() = File(context.noBackupFilesDir, "transfers-v1")
    private class Run(val ticket: Long) { @Volatile var connection: HttpURLConnection? = null }

    private fun work(block: () -> Unit) = serial.execute {
        try { load(); block() } catch (error: Exception) { SafeDiagnostics.report(error) }
    }

    private fun load() {
        if (loaded) return
        check(root.mkdirs() || root.isDirectory)
        maximum.value = context.getSharedPreferences("transfer_queue", Context.MODE_PRIVATE).getInt("limit", 2).coerceIn(1, 4)
        root.listFiles().orEmpty().filter { it.isDirectory }.forEach { dir ->
            val parsed = runCatching {
                AtomicFile(File(dir, "task.json")).openRead().bufferedReader().use { format.decodeFromString<Transfer>(it.readText()) }
            }.getOrNull() ?: return@forEach
            if (parsed.id != dir.name || runCatching { UUID.fromString(parsed.id).toString() }.getOrNull() != parsed.id) return@forEach
            if (parsed.stage == Stage.REMOVING) { discard(dir); return@forEach }
            val bytes = runCatching { RangeTransfer.committedBytes(File(dir, "data")) }.getOrDefault(parsed.bytes)
            val step = if (parsed.step != Step.SAVING && File(dir, "postprocess/state.json").isFile) Step.MERGING else parsed.step
            val restored = parsed.copy(
                stage = if (parsed.stage in setOf(Stage.RUNNING, Stage.INTERRUPTED)) Stage.QUEUED else parsed.stage,
                step = step, speed = -1, eta = -1,
                percent = if (parsed.stage != Stage.COMPLETE && parsed.direct && parsed.total > 0)
                    (100.0 * bytes / parsed.total).toInt() else parsed.percent)
            model[restored.id] = restored
            if (restored.stage == Stage.COMPLETE) cleanCompleted(dir)
            else if (restored != parsed || restored.direct && bytes != restored.bytes) {
                save(if (restored.direct) restored.copy(bytes = bytes) else restored)
            }
        }
        loaded = true
        TransferNetwork.watch { work { networkChanged() } }
        emit()
    }

    private fun dir(id: String) = File(root, id)
    private fun emit() { stream.value = model.values.sortedBy { it.order } }
    private fun save(task: Transfer) {
        val directory = dir(task.id)
        check(directory.mkdirs() || directory.isDirectory)
        val file = AtomicFile(File(directory, "task.json"))
        val out = file.startWrite()
        try {
            out.write(format.encodeToString(task).toByteArray())
            file.finishWrite(out)
        } catch (e: Exception) { file.failWrite(out); throw e }
        model[task.id] = task
    }

    fun lookup(id: String, deliver: (Transfer?) -> Unit) = work {
        val row = model[id]
        android.os.Handler(android.os.Looper.getMainLooper()).post { deliver(row) }
    }
    fun activate() = work { networkChanged() }
    private fun cleanCompleted(directory: File) {
        File(directory, "data").deleteRecursively()
        File(directory, "postprocess").deleteRecursively()
        File(directory, "journal.reserve").delete()
    }
    private fun requiresNetwork(t: Transfer) = t.step == Step.DOWNLOADING &&
        !File(dir(t.id), "postprocess/state.json").isFile && !(t.direct && RangeTransfer.complete(File(dir(t.id), "data")))
    private fun needsFreshCopy(t: Transfer): Boolean {
        if (t.direct || !requiresNetwork(t) || t.info == null) return false
        return t.bytes > 0 || File(dir(t.id), "data").walkTopDown().any { it.isFile && it.length() > 0 }
    }
    private fun freshCopy(t: Transfer): Transfer = t.copy(stage = Stage.RESTART, speed = -1, eta = -1,
        failure = Failure(System.currentTimeMillis(), Step.DOWNLOADING, App.packageInfo.versionName.orEmpty(),
            BundledEngine.version.value ?: BundledEngine.RELEASE, "The saved stream cannot be verified for byte-range resume."))
    private fun networkChanged() {
        model.values.toList().forEach { row ->
            val available = TransferNetwork.available(row.options.wifiOnly)
            if (row.stage == Stage.WAITING_NETWORK && (available || !requiresNetwork(row))) save(row.copy(stage = Stage.QUEUED))
            else if (!available && requiresNetwork(row) && row.stage in setOf(Stage.QUEUED, Stage.RUNNING)) {
                save(row.copy(stage = Stage.WAITING_NETWORK, speed = -1, eta = -1))
                stop(row.id)
                notify(model.getValue(row.id))
            }
        }
        emit()
        pump()
    }

    fun setLimit(value: Int) = work {
        require(value in 1..4)
        context.getSharedPreferences("transfer_queue", Context.MODE_PRIVATE).edit { putInt("limit", value) }
        maximum.value = value
        pump()
    }

    fun enqueue(url: String, options: DownloadUtil.DownloadPreferences, title: String = "", direct: Boolean = false,
                index: Int = 0, stableId: UUID? = null, onSaved: ((Boolean) -> Unit)? = null) = serial.execute {
        val result = runCatching {
            load()
            require(DownloadConsent.isAcknowledged() && DownloadPolicy.accepts(url))
            val id = (stableId ?: UUID.randomUUID()).toString()
            if (id in model) return@runCatching
            val label = title.ifBlank { if (direct) URI(url).path.substringAfterLast('/').ifBlank { URI(url).host } else URI(url).host }
            val order = maxOf(System.currentTimeMillis(), (model.values.maxOfOrNull { it.order } ?: 0L) + 1)
            dir(id).mkdirs()
            File(dir(id), "journal.reserve").writeBytes(ByteArray(128 * 1024))
            save(Transfer(id, url, DownloadPolicy.filename(label), order,
                options.copy(proxyUrl = "", userAgentString = "", commandDirectory = "", sdcardUri = ""), direct, index))
            emit()
        }.onFailure { SafeDiagnostics.report(it) }
        onSaved?.let { callback -> android.os.Handler(android.os.Looper.getMainLooper()).post { callback(result.isSuccess) } }
        if (result.isSuccess) work { pump() }
    }

    fun resume(id: String, restart: Boolean = false) = work {
        val task = model[id] ?: return@work
        if (restart && task.stage == Stage.RESTART) {
            discardData(File(dir(id), "data"))
            File(dir(id), "postprocess").deleteRecursively()
            save(task.copy(stage = Stage.QUEUED, percent = -1, bytes = 0, total = -1, step = Step.DOWNLOADING, info = null, failure = null))
        } else if (task.stage in setOf(Stage.PAUSED, Stage.INTERRUPTED, Stage.FAILED)) save(task.copy(stage = Stage.QUEUED, failure = null))
        else return@work
        emit()
        pump()
    }

    fun pause(id: String) = work {
        val task = model[id] ?: return@work
        if (task.stage !in setOf(Stage.QUEUED, Stage.RUNNING, Stage.WAITING_NETWORK)) return@work
        save(task.copy(stage = Stage.PAUSED, speed = -1, eta = -1))
        stop(id)
        emit()
        notify(model.getValue(id))
        pump()
    }

    fun remove(id: String) = work {
        val task = model[id] ?: return@work
        save(task.copy(stage = Stage.REMOVING))
        stop(id)
        if (id !in active) forget(id)
        emit()
        pump()
    }

    private fun stop(id: String) {
        active[id]?.let { run ->
            CancellationEpoch.stopTask(run.ticket)
            run.connection?.disconnect()
        }
    }
    private fun discardData(data: File) {
        if (data.isDirectory) { ScopedDownloads.discardIncomplete(context, data); data.deleteRecursively() }
    }
    private fun discard(directory: File) { discardData(File(directory, "data")); directory.deleteRecursively() }
    private fun forget(id: String) { discard(dir(id)); model.remove(id); TransferNotifications.clear(context, id) }

    fun serviceReady() = work { starting = false; foreground = true; pump() }
    fun serviceTimeout() = work {
        starting = false
        foreground = false
        model.values.toList().filter { it.stage == Stage.QUEUED || it.stage == Stage.RUNNING }.forEach {
            save(it.copy(stage = Stage.INTERRUPTED)); stop(it.id); notify(model.getValue(it.id))
        }
        emit()
    }

    private fun pump() {
        model.values.toList().filter { it.stage == Stage.QUEUED && it.id !in active && needsFreshCopy(it) }.forEach {
            save(freshCopy(it)); notify(model.getValue(it.id))
        }
        model.values.toList().filter { it.stage == Stage.QUEUED && requiresNetwork(it) && !TransferNetwork.available(it.options.wifiOnly) }.forEach {
            save(it.copy(stage = Stage.WAITING_NETWORK)); notify(model.getValue(it.id))
        }
        val queued = model.values.filter { it.stage == Stage.QUEUED }.sortedBy { it.order }
        if (!foreground) {
            if (queued.isNotEmpty() && !starting && DownloadConsent.isAcknowledged()) {
                starting = true
                try { ContextCompat.startForegroundService(context, Intent(context, TransferService::class.java)) }
                catch (_: IllegalStateException) {
                    starting = false
                    queued.forEach { save(it.copy(stage = Stage.INTERRUPTED)) }
                    emit()
                }
            }
            emit()
            return
        }
        if (queued.isEmpty() && active.isEmpty()) {
            foreground = false
            context.stopService(Intent(context, TransferService::class.java))
            return
        }
        slots.claim(queued.map { it.id }, maximum.value).forEach { id ->
            val task = model.getValue(id).copy(stage = Stage.RUNNING)
            val run = Run(CancellationEpoch.beginTask())
            try {
                save(task)
                active[id] = run
                notify(task)
                workers.execute {
                    val result = runCatching { transfer(task, run) }
                    work { finish(task.id, run, result) }
                }
            } catch (error: Exception) {
                active.remove(id)
                slots.release(id)
                CancellationEpoch.endTask(run.ticket)
                model[id] = task.copy(stage = Stage.INTERRUPTED)
                SafeDiagnostics.report(error)
            }
        }
        if (active.isEmpty() && model.values.none { it.stage == Stage.QUEUED }) {
            foreground = false
            context.stopService(Intent(context, TransferService::class.java))
        }
        emit()
    }

    private fun trimFeed(id: String) {
        val keep = app.kronosera.scarecrow.podcasts.PodcastFeeds.keepFor(id)
        if (keep <= 0) return
        model.values.filter { it.options.feedId == id && it.stage == Stage.COMPLETE }
            .sortedByDescending { it.order }.drop(keep).forEach { old ->
                val remaining = old.output.filterNot { path ->
                    val uri = android.net.Uri.parse(path)
                    val deleted = uri.scheme == "content" && runCatching {
                        if (android.provider.DocumentsContract.isDocumentUri(context, uri))
                            android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri)
                        else context.contentResolver.delete(uri, null, null) > 0
                    }.getOrDefault(false)
                    if (deleted) DatabaseUtil.forgetPath(path)
                    deleted
                }
                if (remaining.isEmpty()) forget(old.id)
                else if (remaining != old.output) save(old.copy(output = remaining))
            }
    }

    private fun notify(task: Transfer) { runCatching { TransferNotifications.show(context, task) } }

    private fun finish(id: String, run: Run, result: Result<List<String>>) {
        CancellationEpoch.endTask(run.ticket)
        active.remove(id)
        slots.release(id)
        val task = model.getValue(id)
        when {
            task.stage == Stage.REMOVING -> forget(id)
            task.stage in setOf(Stage.PAUSED, Stage.WAITING_NETWORK, Stage.QUEUED, Stage.INTERRUPTED) -> {
                val bytes = if (task.direct) runCatching { RangeTransfer.committedBytes(File(dir(id), "data")) }.getOrDefault(task.bytes) else task.bytes
                save(task.copy(bytes = bytes, speed = -1, eta = -1)); notify(model.getValue(id))
            }
            result.isSuccess -> {
                if (task.options.privateMode) forget(id) else {
                    val completed = task.copy(stage = Stage.COMPLETE, percent = 100, output = result.getOrThrow(), bytes = maxOf(task.bytes, task.total))
                    save(completed)
                    cleanCompleted(dir(id))
                    notify(completed)
                    if (completed.options.feedId.isNotEmpty()) trimFeed(completed.options.feedId)
                }
            }
            task.stage == Stage.RUNNING -> {
                File(dir(id), "journal.reserve").delete()
                val error = result.exceptionOrNull() ?: IllegalStateException("Transfer failed")
                val step = if (task.step != Step.SAVING && File(dir(id), "postprocess/state.json").isFile) Step.MERGING else task.step
                val state = when {
                    error is RangeTransfer.RestartRequired -> Stage.RESTART
                    step == Step.DOWNLOADING && !TransferNetwork.available(task.options.wifiOnly) -> Stage.WAITING_NETWORK
                    else -> Stage.FAILED
                }
                val bytes = if (task.direct) runCatching { RangeTransfer.committedBytes(File(dir(id), "data")) }.getOrDefault(task.bytes) else task.bytes
                val failure = Failure(System.currentTimeMillis(), step, App.packageInfo.versionName.orEmpty(),
                    BundledEngine.version.value ?: BundledEngine.RELEASE,
                    SafeDiagnostics.redact(error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName).takeLast(16384))
                save(task.copy(stage = state, step = step, bytes = bytes, speed = -1, eta = -1,
                    failure = if (state == Stage.WAITING_NETWORK) null else failure))
                notify(model.getValue(id))
            }
        }
        emit()
        pump()
    }

    private fun transfer(task: Transfer, run: Run): List<String> {
        check(DownloadConsent.isAcknowledged() && DownloadPolicy.accepts(task.url))
        val data = File(dir(task.id), "data")
        check(data.mkdirs() || data.isDirectory)
        var last = -1000L
        var lastPersist = -5000L
        var previousBytes = task.bytes
        var previousTime = SystemClock.elapsedRealtime()
        fun checkpoint(change: (Transfer) -> Transfer) {
            // Commit the step before the worker touches the destination or starts a merge.
            serial.submit {
                CancellationEpoch.check(run.ticket)
                val row = model.getValue(task.id)
                check(active[task.id] === run && row.stage == Stage.RUNNING)
                val update = change(row)
                save(update); emit(); notify(update)
            }.get()
        }
        fun reportBytes(bytes: Long, total: Long, speed: Long = -1, eta: Long = -1) {
            val now = SystemClock.elapsedRealtime()
            if (now - last < 650 && bytes != total) return
            last = now
            val delta = now - previousTime
            val rate = if (speed >= 0) speed else if (delta > 0 && bytes > previousBytes) (bytes - previousBytes) * 1000 / delta else -1
            previousTime = now
            previousBytes = bytes
            val persist = now - lastPersist >= 4000
            if (persist) lastPersist = now
            work {
                val row = model[task.id] ?: return@work
                if (active[task.id] !== run || row.stage != Stage.RUNNING || row.step != Step.DOWNLOADING) return@work
                val update = row.copy(percent = if (total > 0) (100.0 * bytes / total).toInt().coerceIn(0,100) else -1,
                    bytes = bytes, total = total, speed = rate, eta = if (eta >= 0) eta else if (rate > 0 && total >= bytes) (total - bytes) / rate else -1)
                if (persist) save(update) else model[row.id] = update
                emit(); notify(update)
            }
        }
        if (task.direct) {
            val control = object : RangeTransfer.Control {
                override fun check() = CancellationEpoch.check(run.ticket)
                override fun open(url: java.net.URL) = TransferNetwork.open(url)
                override fun connected(connection: HttpURLConnection) { run.connection = connection; check() }
                override fun progress(bytes: Long, total: Long) = reportBytes(bytes, total)
            }
            val type = if (task.step == Step.SAVING) task.mediaType else {
                val mime = RangeTransfer.download(task.url, data, DownloadPolicy::accepts, control)
                val size = File(data, "payload.part").length()
                checkpoint { it.copy(step = Step.SAVING, mediaType = mime, speed = -1, eta = -1, bytes = size, total = size, percent = 100) }
                mime
            }
            val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(type) ?: if (type.startsWith("audio/")) "audio" else "video"
            val name = if (task.title.contains('.')) task.title else "${task.title}.$extension"
            val uri = ScopedDownloads.publishOne(context, data, File(data, "payload.part"), name, type, type.startsWith("audio/"), run.ticket)
            if (!task.options.privateMode) DatabaseUtil.recordCompleted(DownloadedVideoInfo(0, name, URI(task.url).host, task.url, "", uri, "Direct"))
            return listOf(uri)
        }
        val info = task.info ?: DownloadUtil.fetchVideoInfoFromUrl(task.url, task.index, task.options, run.ticket).getOrThrow().let {
            val selected = VideoInfo(id = it.id, title = task.options.newTitle.ifBlank { it.title }, uploader = it.uploader,
                channel = it.channel, uploaderId = it.uploaderId, webpageUrl = it.webpageUrl, originalUrl = it.originalUrl ?: task.url,
                thumbnail = it.thumbnail, extractor = it.extractor, extractorKey = it.extractorKey, vcodec = it.vcodec, playlist = it.playlist)
            checkpoint { row -> row.copy(title = selected.title, info = selected) }
            selected
        }
        if (task.step == Step.SAVING) return DownloadUtil.onFinishDownloading(run.ticket, true, task.options, info, data.path).getOrThrow()
        if (task.step == Step.MERGING) check(File(dir(task.id), "postprocess/state.json").isFile) { "Saved merge inputs are unavailable" }
        return DownloadUtil.downloadVideo(info, if (task.index == 0) "" else task.url, task.index,
            ProcessKeys.from(task.id), task.options, run.ticket, data,
            beforeSave = { checkpoint { it.copy(step = Step.SAVING, speed = -1, eta = -1) } }
        ) { _, _, line ->
            if (line == "SC_STAGE|MERGING") checkpoint { it.copy(step = Step.MERGING, speed = -1, eta = -1) }
            else if (line.startsWith("SC_PROGRESS|")) {
                val fields = line.split('|')
                fun n(i: Int) = fields.getOrNull(i)?.toDoubleOrNull()?.toLong() ?: -1L
                reportBytes(n(1).coerceAtLeast(0), n(2).takeIf { it > 0 } ?: n(3), n(4), n(5))
            }
        }.getOrThrow()
    }
}
