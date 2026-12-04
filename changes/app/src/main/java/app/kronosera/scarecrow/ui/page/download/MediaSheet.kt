package app.kronosera.scarecrow.ui.page.download

import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kronosera.scarecrow.R
import app.kronosera.scarecrow.transfer.TransferQueue
import app.kronosera.scarecrow.ui.common.AsyncImageImpl
import app.kronosera.scarecrow.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

internal fun parseTimestamp(text: String): Int? {
    val fields = text.trim().split(':')
    if (fields.size !in 1..3) return null
    var total = 0L
    for ((i, field) in fields.withIndex()) {
        val n = field.toIntOrNull()?.takeIf { field.all(Char::isDigit) } ?: return null
        if (i > 0 && n >= 60) return null
        total = total * 60 + n
        if (total > Int.MAX_VALUE) return null
    }
    return total.toInt()
}

@Composable
internal fun Choice(label: String, value: String, choices: List<Pair<String,String>>, change: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text(label + " · " + choices.find { it.first == value }?.second.orEmpty()) }
        DropdownMenu(open, { open = false }) {
            choices.forEach { (id, name) -> DropdownMenuItem(text = { Text(name) }, onClick = { change(id); open = false }) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MediaSheet(url: String, dismiss: () -> Unit) {
    var attempt by rememberSaveable(url) { mutableIntStateOf(0) }
    var info by remember(url, attempt) { mutableStateOf<VideoInfo?>(null) }
    var error by remember(url, attempt) { mutableStateOf<String?>(null) }
    LaunchedEffect(url, attempt) {
        val result = withContext(Dispatchers.IO) { DownloadUtil.fetchVideoInfoFromUrl(url) }
        result.onSuccess { info = it }.onFailure { error = SafeDiagnostics.error(it).take(200) }
    }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
            .padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val media = info
            if (media == null) {
                Text(url, maxLines = 2)
                if (error == null) LinearProgressIndicator(Modifier.fillMaxWidth()) else {
                    Text(stringResource(R.string.fetch_info_error_msg) + " " + error)
                    TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.sc_again)) }
                }
            } else MediaOptions(url, media, dismiss)
        }
    }
}

@Composable
private fun MediaOptions(url: String, media: VideoInfo, dismiss: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("media_choices", 0) }
    val defaults = remember(url) { DownloadUtil.DownloadPreferences() }
    val formats = media.formats.orEmpty()
    val languageCode = remember { Regex("[a-zA-Z0-9_-]+") }
    val languages = formats.filter { it.acodec != null && it.acodec != "none" }.mapNotNull { it.language }.distinct().filter(languageCode::matches)
    val captions = (media.subtitles.keys + media.automaticCaptions.keys).filter { languageCode.matches(it) && it != "live_chat" }
    var audio by rememberSaveable { mutableStateOf(defaults.extractAudio) }
    var clip by rememberSaveable { mutableStateOf(false) }
    var start by rememberSaveable { mutableStateOf("0:00") }
    var end by rememberSaveable { mutableStateOf(media.duration?.toInt()?.toString().orEmpty()) }
    var mark by rememberSaveable { mutableStateOf(false) }
    var rememberLang by rememberSaveable { mutableStateOf(prefs.getBoolean("remember", false)) }
    var lang by rememberSaveable { mutableStateOf(prefs.getString("audio", "").orEmpty().takeIf { it in languages }.orEmpty()) }
    var sub by rememberSaveable { mutableStateOf(prefs.getString("sub", "").orEmpty().takeIf { it in captions }.orEmpty()) }
    var sidecar by rememberSaveable { mutableStateOf(false) }
    var height by rememberSaveable { mutableStateOf("") }
    var audioRate by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf(false) }
    val queueId = rememberSaveable(url) { UUID.randomUUID().toString() }
    val auto = stringResource(R.string.sc_auto)
    val original = stringResource(R.string.sc_original_language)
    fun languageName(code: String) = Locale.forLanguageTag(code).displayName.ifBlank { code }
    media.thumbnail?.let { AsyncImageImpl(it, null, Modifier.fillMaxWidth().height(120.dp)) }
    Text(media.title, style = MaterialTheme.typography.titleLarge)
    media.duration?.let { Text(DateUtils.formatElapsedTime(it.toLong())) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(!audio, { audio = false }, { Text(stringResource(R.string.video)) })
        FilterChip(audio, { audio = true }, { Text(stringResource(R.string.audio)) })
    }
    if (!audio) {
        val sizes = formats.mapNotNull { it.height?.toInt() }.filter { it > 0 }.distinct().sortedDescending()
        if (sizes.isNotEmpty()) Choice(stringResource(R.string.quality), height, listOf("" to auto) + sizes.map { it.toString() to "${it}p" }) { height = it }
    } else {
        val rates = formats.filter { it.vcodec == "none" }.mapNotNull { it.abr?.toInt() }.filter { it > 0 }.distinct().sortedDescending()
        if (rates.isNotEmpty()) Choice(stringResource(R.string.quality), audioRate, listOf("" to auto) + rates.map { it.toString() to "$it kbps" }) { audioRate = it }
    }
    if (languages.isNotEmpty()) Choice(stringResource(R.string.sc_sound), lang, listOf("" to auto) + languages.map { code ->
        val isOriginal = formats.any { it.language == code && it.formatNote?.contains("original", true) == true }
        code to (languageName(code) + if (isOriginal) " · $original" else "")
    }) { lang = it }
    if (!audio && captions.isNotEmpty()) {
        Choice(stringResource(R.string.sc_captions), sub, listOf("" to stringResource(R.string.sc_off)) + captions.map {
            it to (languageName(it) + if (it !in media.subtitles) " · $auto" else "")
        }) { sub = it }
        if (sub.isNotEmpty()) FilterChip(sidecar, { sidecar = !sidecar }, { Text(stringResource(R.string.sc_sidecar)) })
    }
    if (languages.isNotEmpty() || captions.isNotEmpty()) FilterChip(rememberLang, { rememberLang = !rememberLang }, { Text(stringResource(R.string.sc_remember)) })
    Choice(stringResource(R.string.sc_range), clip.toString(), listOf("false" to stringResource(R.string.sc_full), "true" to stringResource(R.string.sc_clip))) { clip = it.toBoolean() }
    val from = parseTimestamp(start)
    val until = parseTimestamp(end)
    val valid = from != null && until != null && from < until && (media.duration == null || until <= media.duration)
    if (clip) {
        val chapters = media.chapters.orEmpty().filter { it.startTime != null && it.endTime != null }
        if (chapters.isNotEmpty()) Choice(stringResource(R.string.sc_chapter), chapters.indexOfFirst {
            it.startTime?.toInt() == from && it.endTime?.toInt() == until
        }.toString(), listOf("-1" to stringResource(R.string.sc_manual)) + chapters.mapIndexed { i, ch -> i.toString() to (ch.title.orEmpty() + " · " + DateUtils.formatElapsedTime(ch.startTime!!.toLong())) }) {
            chapters.getOrNull(it.toInt())?.let { ch -> start = ch.startTime!!.toInt().toString(); end = ch.endTime!!.toInt().toString() }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(start, { start = it }, Modifier.weight(1f), label = { Text(stringResource(R.string.start)) }, singleLine = true)
            OutlinedTextField(end, { end = it }, Modifier.weight(1f), label = { Text(stringResource(R.string.sc_end)) }, singleLine = true)
        }
        Text(if (valid) DateUtils.formatElapsedTime((until!! - from!!).toLong()) else stringResource(R.string.sc_invalid))
    }
    if (!audio) FilterChip(mark, { mark = !mark }, { Text(stringResource(R.string.sc_mark)) })
    Button(enabled = !pending && (!clip || valid), modifier = Modifier.fillMaxWidth(), onClick = {
        if (pending) return@Button
        if (android.os.Build.VERSION.SDK_INT < 29 && ScopedSettings.tree(ctx, audio).isEmpty()) {
            Toast.makeText(ctx, R.string.choose_download_folder, Toast.LENGTH_LONG).show()
            return@Button
        }
        pending = true
        val locale = if (lang.isEmpty()) "" else "[language=$lang]"
        val res = if (height.isEmpty()) "" else "[height=$height]"
        val selector = when {
            audio && audioRate.isNotEmpty() -> "ba$locale[abr<=" + (audioRate.toInt()+1) + "]"
            audio && locale.isNotEmpty() -> "ba$locale/b$locale"
            audio || (locale.isEmpty() && res.isEmpty()) -> ""
            else -> "bv$res+ba$locale/b$res$locale"
        }
        val subtitles = !audio && sub.isNotEmpty()
        val options = defaults.copy(extractAudio = audio, formatIdString = selector, downloadSubtitle = subtitles,
            subtitleLanguage = sub, autoSubtitle = subtitles && sub !in media.subtitles, autoTranslatedSubtitles = true,
            embedSubtitle = subtitles && !sidecar, keepSubtitle = subtitles && sidecar,
            mergeToMkv = !audio && ((subtitles && !sidecar) || mark || defaults.mergeToMkv),
            markSponsor = mark && !audio, sponsorBlock = false,
            videoClips = if (clip) listOf(VideoClip(from!!, until!!)) else emptyList())
        TransferQueue.enqueue(url, options, media.title, stableId = UUID.fromString(queueId), onSaved = { ok ->
            pending = false
            if (ok) {
                prefs.edit().putBoolean("remember", rememberLang).putString("audio", if (rememberLang) lang else "")
                    .putString("sub", if (rememberLang) sub else "").apply()
                Toast.makeText(ctx, R.string.sc_queued, Toast.LENGTH_SHORT).show()
                dismiss()
            } else Toast.makeText(ctx, R.string.sc_queue_error, Toast.LENGTH_LONG).show()
        })
    }) { Text(stringResource(R.string.download)) }
}
