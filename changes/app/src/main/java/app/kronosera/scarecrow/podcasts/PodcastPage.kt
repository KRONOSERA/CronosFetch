package app.kronosera.scarecrow.podcasts

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kronosera.scarecrow.R
import app.kronosera.scarecrow.ui.component.BackButton
import app.kronosera.scarecrow.ui.page.download.Choice
import app.kronosera.scarecrow.util.DownloadPolicy
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PodcastPage(back: () -> Unit) {
    val feeds by PodcastFeeds.feeds.collectAsState()
    val scope = rememberCoroutineScope()
    var url by rememberSaveable { mutableStateOf("") }
    var audio by rememberSaveable { mutableStateOf(true) }
    var wifi by rememberSaveable { mutableStateOf(true) }
    var keep by rememberSaveable { mutableStateOf("") }
    var resolution by rememberSaveable { mutableStateOf("3") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    fun run(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try { error = ""; action() } catch (e: Exception) { error = e.localizedMessage.orEmpty() }
            finally { busy = false }
        }
    }
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.sc_feeds)) }, navigationIcon = { BackButton(back) }) }) { insets ->
        LazyColumn(Modifier.padding(insets), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                OutlinedTextField(url, { url = it.trim() }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.sc_playlist)) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(audio, { audio = !audio }, { Text(stringResource(if (audio) R.string.audio else R.string.video)) })
                    FilterChip(wifi, { wifi = !wifi }, { Text(stringResource(R.string.sc_wifi)) })
                }
                if (!audio) Choice(stringResource(R.string.quality), resolution, listOf("4" to "720p", "3" to "1080p", "2" to "1440p")) { resolution = it }
                OutlinedTextField(keep, { if (it.length <= 4 && it.all(Char::isDigit)) keep = it }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.sc_keep)) }, supportingText = { Text(stringResource(R.string.sc_keep_hint)) })
                Button(enabled = !busy && DownloadPolicy.accepts(url), onClick = {
                    run { PodcastFeeds.follow(url, audio, wifi, resolution.toInt(), keep.toIntOrNull() ?: 0); url = "" }
                }) { Text(stringResource(R.string.sc_follow)) }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
            items(feeds, key = { it.id }) { feed ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(feed.title, style = MaterialTheme.typography.titleMedium)
                        Text(DateFormat.getDateTimeInstance().format(Date(feed.checked)))
                        Text(if (feed.error.isEmpty()) stringResource(R.string.sc_added, feed.added) else feed.error)
                        TextButton(enabled = !busy && !feed.paused, onClick = { run { PodcastFeeds.checkFeed(feed.id) } }) { Text(stringResource(R.string.sc_check)) }
                        Row {
                            TextButton(enabled = !busy, onClick = { run { PodcastFeeds.change(feed.id, false) } }) { Text(stringResource(if (feed.paused) R.string.sc_continue_feed else R.string.sc_pause_feed)) }
                            TextButton(enabled = !busy, onClick = { run { PodcastFeeds.change(feed.id, true) } }) { Text(stringResource(R.string.sc_unfollow)) }
                        }
                    }
                }
            }
        }
    }
}
