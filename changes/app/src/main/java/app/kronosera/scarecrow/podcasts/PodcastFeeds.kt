package app.kronosera.scarecrow.podcasts

import android.app.job.*
import android.content.ComponentName
import app.kronosera.scarecrow.App
import app.kronosera.scarecrow.R
import app.kronosera.scarecrow.transfer.TransferNetwork
import app.kronosera.scarecrow.transfer.TransferQueue
import app.kronosera.scarecrow.util.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import java.util.UUID

@Serializable
internal data class Feed(val id: String, val url: String, val title: String, val audio: Boolean, val wifi: Boolean,
    val resolution: Int, val keep: Int, val seen: Set<String>, val paused: Boolean = false,
    val checked: Long = 0, val added: Int = 0, val error: String = "")

internal object PodcastFeeds {
    private val ctx get() = App.context
    private val prefs get() = ctx.getSharedPreferences("podcasts", 0)
    private val mutex = Mutex()
    private val state by lazy { MutableStateFlow(Json.decodeFromString<List<Feed>>(prefs.getString("feeds", "[]")!!)) }
    val feeds get() = state.asStateFlow()
    private fun save(items: List<Feed>) {
        check(prefs.edit().putString("feeds", Json.encodeToString(items)).commit())
        state.value = items
    }
    private fun schedule() {
        val scheduler = ctx.getSystemService(JobScheduler::class.java)
        if (state.value.none { !it.paused }) scheduler.cancel(5105)
        else scheduler.schedule(JobInfo.Builder(5105, ComponentName(ctx, PodcastJob::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(6 * 3600_000L).build())
    }
    private fun playlist(url: String, wifi: Boolean): PlaylistResult {
        check(TransferNetwork.available(wifi)) { ctx.getString(R.string.sc_network) }
        val ticket = CancellationEpoch.beginTask()
        try {
            return DownloadUtil.getPlaylistOrVideoInfo(url, DownloadUtil.DownloadPreferences(wifiOnly = wifi), ticket).getOrThrow() as? PlaylistResult
                ?: error(ctx.getString(R.string.sc_playlist_required))
        } finally { CancellationEpoch.endTask(ticket) }
    }
    suspend fun follow(url: String, audio: Boolean, wifi: Boolean, resolution: Int, keep: Int) = withContext(Dispatchers.IO) {
        mutex.withLock {
            require(state.value.none { it.url == url }) { ctx.getString(R.string.sc_followed) }
            val list = playlist(url, wifi)
            val seen = requireNotNull(list.entries).mapNotNull { it.id }.toSet()
            val feed = Feed(UUID.randomUUID().toString(), url, list.title.orEmpty().ifBlank { url }, audio, wifi,
                resolution, keep, seen, checked = System.currentTimeMillis())
            save(state.value + feed)
            schedule()
        }
    }
    suspend fun change(id: String, remove: Boolean) = withContext(Dispatchers.IO) {
        mutex.withLock {
            save(if (remove) state.value.filterNot { it.id == id }
                else state.value.map { if (it.id == id) it.copy(paused = !it.paused) else it })
            schedule()
        }
    }
    suspend fun checkFeed(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            var feed = state.value.find { it.id == id && !it.paused } ?: return@withLock
            fun update(value: Feed) {
                feed = value
                save(state.value.map { if (it.id == id) value else it })
            }
            var count = 0
            try {
                val entries = requireNotNull(playlist(feed.url, feed.wifi).entries)
                for (episode in entries.asReversed()) {
                    ensureActive()
                    val key = episode.id ?: continue
                    if (key in feed.seen) continue
                    val source = episode.url?.takeIf(DownloadPolicy::accepts) ?: continue
                    val taskId = UUID.nameUUIDFromBytes((id + ":" + key).toByteArray())
                    val options = DownloadUtil.DownloadPreferences(extractAudio = feed.audio, wifiOnly = feed.wifi,
                        videoResolution = feed.resolution, formatSorting = false, privateMode = false, feedId = id)
                    val saved = suspendCoroutine<Boolean> { continuation ->
                        TransferQueue.enqueue(source, options, episode.title.orEmpty(), stableId = taskId, onSaved = { continuation.resume(it) })
                    }
                    check(saved) { ctx.getString(R.string.sc_queue_error) }
                    update(feed.copy(seen = feed.seen + key))
                    count++
                }
                update(feed.copy(checked = System.currentTimeMillis(), added = count, error = ""))
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                update(feed.copy(checked = System.currentTimeMillis(), added = count, error = SafeDiagnostics.error(e)))
            }
        }
    }
    fun keepFor(id: String) = state.value.firstOrNull { it.id == id }?.keep ?: 0
}

class PodcastJob : JobService() {
    private var work: Job? = null
    override fun onStartJob(params: JobParameters): Boolean {
        work = App.applicationScope.launch(Dispatchers.IO) {
            try { PodcastFeeds.feeds.value.filterNot { it.paused }.forEach { PodcastFeeds.checkFeed(it.id) } }
            finally { if (isActive) withContext(Dispatchers.Main) { jobFinished(params, false) } }
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean { work?.cancel(); return true }
}
