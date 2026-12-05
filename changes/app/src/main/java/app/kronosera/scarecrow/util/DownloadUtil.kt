// Modifications Copyright (c) 2026 KRONOSERA
// 2026-11-22: Move the source to the Scarecrow Kotlin namespace.

package app.kronosera.scarecrow.util

import android.media.MediaCodecList
import android.os.Build
import androidx.annotation.CheckResult
import app.kronosera.scarecrow.App.Companion.context
import app.kronosera.scarecrow.R
import app.kronosera.scarecrow.database.objects.DownloadedVideoInfo
import app.kronosera.scarecrow.util.FileUtil.getArchiveFile
import app.kronosera.scarecrow.util.FileUtil.getConfigFile
import app.kronosera.scarecrow.util.FileUtil.getFileName
import app.kronosera.scarecrow.util.PreferenceUtil.getBoolean
import app.kronosera.scarecrow.util.PreferenceUtil.getInt
import app.kronosera.scarecrow.util.PreferenceUtil.getString
import app.kronosera.scarecrow.util.PreferenceUtil.updateBoolean
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDLResponse
import kotlinx.serialization.json.Json
import java.util.Locale


object DownloadUtil {

    private val jsonFormat = Json {
        ignoreUnknownKeys = true
    }

    private const val TAG = "DownloadUtil"


    const val BASENAME = "%(title).200B"

    const val EXTENSION = ".%(ext)s"

    private const val ID = "[%(id)s]"

    private const val CLIP_TIMESTAMP = "%(section_start)d-%(section_end)d"

    const val OUTPUT_TEMPLATE_DEFAULT = BASENAME + EXTENSION

    const val OUTPUT_TEMPLATE_ID = "$BASENAME $ID$EXTENSION"

    private const val OUTPUT_TEMPLATE_CLIPS = "$BASENAME [$CLIP_TIMESTAMP]$EXTENSION"

    private const val OUTPUT_TEMPLATE_CHAPTERS =
        "chapter:$BASENAME/%(section_number)d - %(section_title).200B$EXTENSION"

    private const val OUTPUT_TEMPLATE_SPLIT = "$BASENAME/$OUTPUT_TEMPLATE_DEFAULT"

    private const val PLAYLIST_TITLE_SUBDIRECTORY_PREFIX = "%(playlist)s/"

    private const val CROP_ARTWORK_COMMAND =
        """--ppa "ffmpeg: -c:v mjpeg -vf crop=\"'if(gt(ih,iw),iw,ih)':'if(gt(iw,ih),ih,iw)'\"""""


    private fun requestFor(url: String): YoutubeDLRequest {
        EngineReady.await()
        check(DownloadConsent.isAcknowledged()) { context.getString(R.string.download_notice_title) }
        require(DownloadPolicy.accepts(url)) { context.getString(R.string.unsupported_download_url) }
        return YoutubeDLRequest(url).apply {
            addOption("--ignore-config")
            addOption("--no-plugin-dirs")
            addOption("--no-remote-components")
            addOption("--no-geo-bypass")
        }
    }

    @CheckResult
    fun getPlaylistOrVideoInfo(
        playlistURL: String, downloadPreferences: DownloadPreferences = DownloadPreferences(), ticket: Long = CancellationEpoch.snapshot(),
    ): Result<YoutubeDLInfo> = YoutubeDL.runCatching {
        EngineReady.await()
        ToastUtil.makeToastSuspend(context.getString(R.string.fetching_playlist_info))
        val request = requestFor(playlistURL)
        with(request) {
//            addOption("--compat-options", "no-youtube-unavailable-videos")
            addOption("--flat-playlist")
            addOption("--dump-single-json")
            addOption("-o", BASENAME)
            addOption("-R", "1")
            addOption("--socket-timeout", "30")
            downloadPreferences.run {
                if (extractAudio) {
                    addOption("-x")
                }
                applyFormatSorter(this, toFormatSorter())
                if (forceIpv4) {
                    addOption("-4")
                }
                if (restrictFilenames) {
                    addOption("--restrict-filenames")
                }
            }
        }
        NativeExecution.execute(request, ProcessKeys.from(playlistURL), ticket = ticket, wifiOnly = downloadPreferences.wifiOnly).out.run {
            val playlistInfo = jsonFormat.decodeFromString<PlaylistResult>(this)
            if (playlistInfo.type != "playlist") {
                jsonFormat.decodeFromString<VideoInfo>(this)
            } else playlistInfo
        }
    }


    @CheckResult
    private fun getVideoInfo(request: YoutubeDLRequest, ticket: Long, wifiOnly: Boolean): Result<VideoInfo> = request.runCatching {
        EngineReady.await()
        val response: YoutubeDLResponse = NativeExecution.execute(request, ticket = ticket, wifiOnly = wifiOnly)
        jsonFormat.decodeFromString(response.out)
    }


    @CheckResult
    fun fetchVideoInfoFromUrl(
        url: String, playlistItem: Int = 0,
        preferences: DownloadPreferences = DownloadPreferences(),
        ticket: Long = CancellationEpoch.snapshot(),
    ): Result<VideoInfo> {
        with(preferences) {
            val request = runCatching { requestFor(url) }
                .getOrElse { return Result.failure(it) }.apply {
                addOption("-o", BASENAME)
                if (restrictFilenames) {
                    addOption("--restrict-filenames")
                }
                if (extractAudio) {
                    addOption("-x")
                }
                applyFormatSorter(this@with, toFormatSorter())
                if (forceIpv4) {
                    addOption("-4")
                }
                /*            if (debug) {
                                addOption("-v")
                            }*/
                if (autoSubtitle) {
                    addOption("--write-auto-subs")
                    if (!autoTranslatedSubtitles) {
                        addOption("--extractor-args", "youtube:skip=translated_subs")
                    }
                }
                if (playlistItem != 0) {
                    addOption("--playlist-items", playlistItem)
                    addOption("--dump-json")
                } else {
                    addOption("--dump-single-json")
                }
                addOption("-R", "1")
                addOption("--no-playlist")
                addOption("--socket-timeout", "30")
            }
            return getVideoInfo(request, ticket, wifiOnly)
        }
    }

    @kotlinx.serialization.Serializable
    data class DownloadPreferences(
        val extractAudio: Boolean = PreferenceUtil.getValue(EXTRACT_AUDIO),
        val createThumbnail: Boolean = PreferenceUtil.getValue(THUMBNAIL),
        val downloadPlaylist: Boolean = PreferenceUtil.getValue(PLAYLIST),
        val subdirectoryExtractor: Boolean = PreferenceUtil.getValue(SUBDIRECTORY_EXTRACTOR),
        val subdirectoryPlaylistTitle: Boolean = SUBDIRECTORY_PLAYLIST_TITLE.getBoolean(),
        val commandDirectory: String = COMMAND_DIRECTORY.getString(),
        val downloadSubtitle: Boolean = PreferenceUtil.getValue(SUBTITLE),
        val embedSubtitle: Boolean = EMBED_SUBTITLE.getBoolean(),
        val keepSubtitle: Boolean = KEEP_SUBTITLE_FILES.getBoolean(),
        val subtitleLanguage: String = SUBTITLE_LANGUAGE.getString(),
        val autoSubtitle: Boolean = PreferenceUtil.getValue(AUTO_SUBTITLE),
        val autoTranslatedSubtitles: Boolean = AUTO_TRANSLATED_SUBTITLES.getBoolean(),
        val convertSubtitle: Int = CONVERT_SUBTITLE.getInt(),
        val concurrentFragments: Int = CONCURRENT.getInt(),
        val markSponsor: Boolean = false,
        val feedId: String = "",
        val wifiOnly: Boolean = false,
        val sponsorBlock: Boolean = PreferenceUtil.getValue(SPONSORBLOCK),
        val sponsorBlockCategory: String = PreferenceUtil.getSponsorBlockCategories(),
        val cookies: Boolean = COOKIES.getBoolean(),
        val aria2c: Boolean = PreferenceUtil.getValue(ARIA2C),
        val audioFormat: Int = AUDIO_FORMAT.getInt(),
        val audioQuality: Int = AUDIO_QUALITY.getInt(),
        val convertAudio: Boolean = AUDIO_CONVERT.getBoolean(),
        val formatSorting: Boolean = FORMAT_SORTING.getBoolean(),
        val sortingFields: String = SORTING_FIELDS.getString(),
        val audioConvertFormat: Int = PreferenceUtil.getAudioConvertFormat(),
        val videoFormat: Int = PreferenceUtil.getVideoFormat(),
        val formatIdString: String = "",
        val videoResolution: Int = PreferenceUtil.getVideoResolution(),
        val privateMode: Boolean = PreferenceUtil.getValue(PRIVATE_MODE),
        val rateLimit: Boolean = PreferenceUtil.getValue(RATE_LIMIT),
        val maxDownloadRate: String = PreferenceUtil.getMaxDownloadRate(),
        val privateDirectory: Boolean = PreferenceUtil.getValue(PRIVATE_DIRECTORY),
        val cropArtwork: Boolean = PreferenceUtil.getValue(CROP_ARTWORK),
        val sdcard: Boolean = PreferenceUtil.getValue(SDCARD_DOWNLOAD),
        val sdcardUri: String = SDCARD_URI.getString(),
        val embedThumbnail: Boolean = EMBED_THUMBNAIL.getBoolean(),
        val videoClips: List<VideoClip> = emptyList(),
        val splitByChapter: Boolean = false,
        val debug: Boolean = DEBUG.getBoolean(),
        val proxy: Boolean = PROXY.getBoolean(),
        val proxyUrl: String = PROXY_URL.getString(),
        val newTitle: String = "",
        val userAgentString: String = USER_AGENT_STRING.run {
            if (USER_AGENT.getBoolean()) getString() else ""
        },
        val outputTemplate: String = OUTPUT_TEMPLATE.getString(),
        val useDownloadArchive: Boolean = DOWNLOAD_ARCHIVE.getBoolean(),
        val embedMetadata: Boolean = EMBED_METADATA.getBoolean(),
        val restrictFilenames: Boolean = RESTRICT_FILENAMES.getBoolean(),
        val supportAv1HardwareDecoding: Boolean = checkIfAv1HardwareAccelerated(),
        val forceIpv4: Boolean = FORCE_IPV4.getBoolean(),
        val mergeAudioStream: Boolean = false,
        val mergeToMkv: Boolean = (downloadSubtitle && embedSubtitle) || MERGE_OUTPUT_MKV.getBoolean()
    )

    private fun YoutubeDLRequest.useDownloadArchive(): YoutubeDLRequest =
        this.addOption("--download-archive", context.getArchiveFile().absolutePath)


    private fun YoutubeDLRequest.enableAria2c() {
        addOption("--downloader", "libaria2c.so")
        addOption("--external-downloader-args", "aria2c:\"--summary-interval=1\"")
    }

    private fun YoutubeDLRequest.addOptionsForVideoDownloads(
        downloadPreferences: DownloadPreferences,
    ): YoutubeDLRequest = this.apply {
        downloadPreferences.run {
            addOption("--add-metadata")
            addOption("--no-embed-info-json")
            if (formatIdString.isNotEmpty()) {
                addOption("-f", formatIdString)
                if (mergeAudioStream) {
                    addOption("--audio-multistreams")
                }
            } else {
                applyFormatSorter(this, toFormatSorter())
            }
            if (downloadSubtitle) {
                if (videoClips.isNotEmpty()) addOption("--sub-format", "vtt/srt")
                if (autoSubtitle) {
                    addOption("--write-auto-subs")
                    if (!autoTranslatedSubtitles) {
                        addOption("--extractor-args", "youtube:skip=translated_subs")
                    }
                }
                subtitleLanguage.takeIf { it.isNotEmpty() }?.let { addOption("--sub-langs", it) }
                if (embedSubtitle) {
                    addOption("--embed-subs")
                    if (keepSubtitle) {
                        addOption("--write-subs")
                    }
                } else {
                    addOption("--write-subs")
                }
                when (convertSubtitle) {
                    CONVERT_ASS -> addOption("--convert-subs", "ass")
                    CONVERT_SRT -> addOption("--convert-subs", "srt")
                    CONVERT_VTT -> addOption("--convert-subs", "vtt")
                    CONVERT_LRC -> addOption("--convert-subs", "lrc")
                    else -> {}
                }
            }
            if (mergeToMkv) {
                addOption("--remux-video", "mkv")
                addOption("--merge-output-format", "mkv")
            }
            if (embedThumbnail) {
                addOption("--embed-thumbnail")
            }
            addOption("--embed-chapters")
        }
    }


    @CheckResult
    private fun DownloadPreferences.toAudioFormatSorter(): String = this.run {
        val format = when (audioFormat) {
            M4A -> "acodec:aac"
            OPUS -> "acodec:opus"
            else -> ""
        }
        val quality = when (audioQuality) {
            HIGH -> "abr~192"
            MEDIUM -> "abr~128"
            LOW -> "abr~64"
            else -> ""
        }
        return@run connectWithDelimiter(format, quality, delimiter = ",")
    }

    @CheckResult
    private fun DownloadPreferences.toVideoFormatSorter(): String = this.run {
        val format = when (videoFormat) {
            FORMAT_COMPATIBILITY -> "proto,vcodec:h264,ext"
            FORMAT_QUALITY -> if (supportAv1HardwareDecoding) {
                "vcodec:av01"
            } else {
                "vcodec:vp9.2"
            }

            else -> ""
        }
        val res = when (videoResolution) {
            1 -> "res:2160"
            2 -> "res:1440"
            3 -> "res:1080"
            4 -> "res:720"
            5 -> "res:480"
            6 -> "res:360"
            7 -> "+res"
            else -> ""
        }
        return@run connectWithDelimiter(format, res, delimiter = ",")
    }

    private fun YoutubeDLRequest.applyFormatSorter(
        preferences: DownloadPreferences, sorter: String
    ) = preferences.run {
        if (formatSorting && sortingFields.isNotEmpty()) addOption("-S", sortingFields)
        else if (sorter.isNotEmpty()) addOption("-S", sorter) else {
        }
    }

    @CheckResult
    fun DownloadPreferences.toFormatSorter(): String = connectWithDelimiter(
        this.toVideoFormatSorter(), this.toAudioFormatSorter(), delimiter = ","
    )

    private fun YoutubeDLRequest.addOptionsForAudioDownloads(
        id: String, preferences: DownloadPreferences, playlistUrl: String
    ): YoutubeDLRequest = this.apply {
        with(preferences) {
            addOption("-x")
            if (downloadSubtitle) {
                addOption("--write-subs")

                if (autoSubtitle) {
                    addOption("--write-auto-subs")
                    if (!autoTranslatedSubtitles) {
                        addOption("--extractor-args", "youtube:skip=translated_subs")
                    }
                }
                subtitleLanguage.takeIf { it.isNotEmpty() }?.let { addOption("--sub-langs", it) }
                when (convertSubtitle) {
                    CONVERT_ASS -> addOption("--convert-subs", "ass")
                    CONVERT_SRT -> addOption("--convert-subs", "srt")
                    CONVERT_VTT -> addOption("--convert-subs", "vtt")
                    CONVERT_LRC -> addOption("--convert-subs", "lrc")
                    else -> {}
                }
            }
            if (formatIdString.isNotEmpty()) {
                addOption("-f", formatIdString)
                if (mergeAudioStream) {
                    addOption("--audio-multistreams")
                }
            } else if (convertAudio) {
                when (audioConvertFormat) {
                    CONVERT_MP3 -> {
                        addOption("--audio-format", "mp3")
                    }

                    CONVERT_M4A -> {
                        addOption("--audio-format", "m4a")
                    }
                }
            } else {
                applyFormatSorter(preferences, toAudioFormatSorter())
            }

            if (embedMetadata) {
                addOption("--embed-metadata")
                addOption("--embed-thumbnail")
                addOption("--convert-thumbnails", "jpg")

                if (cropArtwork) {
                    val configFile = context.getConfigFile(ProcessKeys.from(id))
                    FileUtil.writeContentToFile(CROP_ARTWORK_COMMAND, configFile)
                    addOption("--config", configFile.absolutePath)
                }
            }
            addOption("--parse-metadata", "%(release_year,upload_date)s:%(meta_date)s")

            if (playlistUrl.isNotEmpty()) {
                addOption("--parse-metadata", "%(album,playlist,title)s:%(meta_album)s")
                addOption(
                    "--parse-metadata", "%(track_number,playlist_index)d:%(meta_track)s"
                )
            } else {
                addOption("--parse-metadata", "%(album,title)s:%(meta_album)s")
            }
        }


    }

    private fun insertInfoIntoDownloadHistory(
        videoInfo: VideoInfo, filePaths: List<String>
    ): List<String> = filePaths.onEach {
        DatabaseUtil.insertInfo(videoInfo.toDownloadedVideoInfo(videoPath = it))
    }

    private fun VideoInfo.toDownloadedVideoInfo(
        id: Int = 0, videoPath: String
    ): DownloadedVideoInfo = this.run {
        DownloadedVideoInfo(
            id = id,
            videoTitle = title,
            videoAuthor = uploader ?: channel ?: uploaderId.toString(),
            videoUrl = webpageUrl ?: originalUrl.toString(),
            thumbnailUrl = thumbnail.toHttpsUrl(),
            videoPath = videoPath,
            extractor = extractorKey
        )
    }

    private fun insertSplitChapterIntoHistory(videoInfo: VideoInfo, filePaths: List<String>) =
        filePaths.onEach {
            DatabaseUtil.insertInfo(
                videoInfo.toDownloadedVideoInfo(videoPath = it).copy(videoTitle = it.getFileName())
            )
        }

    @CheckResult
    fun downloadVideo(
        videoInfo: VideoInfo? = null,
        playlistUrl: String = "",
        playlistItem: Int = 0,
        taskId: String,
        downloadPreferences: DownloadPreferences,
        ticket: Long = CancellationEpoch.snapshot(),
        taskDirectory: java.io.File? = null,
        beforeSave: (() -> Unit)? = null,
        progressCallback: ((Float, Long, String) -> Unit)?
    ): Result<List<String>> {
        if (videoInfo == null) return Result.failure(Throwable(context.getString(R.string.fetch_info_error_msg)))

        try {
            with(downloadPreferences) {
            val url = playlistUrl.ifEmpty {
                videoInfo.originalUrl ?: videoInfo.webpageUrl ?: return Result.failure(
                    Throwable(
                        context.getString(R.string.fetch_info_error_msg)
                    )
                )
            }
            val request = runCatching { requestFor(url) }
                .getOrElse { return Result.failure(it) }
            val staging = taskDirectory ?: ScopedDownloads.taskDirectory(context)
            val pathBuilder = StringBuilder(staging.absolutePath)
            val outputBuilder = StringBuilder()

            request.apply {
                addOption("--no-mtime")
                if (taskDirectory != null) addOption("--progress-template",
                    "download:SC_PROGRESS|%(progress.downloaded_bytes)s|%(progress.total_bytes)s|%(progress.total_bytes_estimate)s|%(progress.speed)s|%(progress.eta)s")
//                addOption("-v")
                if (restrictFilenames) {
                    addOption("--restrict-filenames")
                }
                if (forceIpv4) {
                    addOption("-4")
                }
                if (useDownloadArchive) {
                    val archiveFile = context.getArchiveFile()
                    val archiveFileContent = archiveFile.readText()
                    if (archiveFileContent.contains("${videoInfo.extractor} ${videoInfo.id}")) {
                        return Result.failure(YoutubeDLException(context.getString(R.string.download_archive_error)))
                    }
                }

                if (rateLimit && maxDownloadRate.isNumberInRange(1, 1000000)) {
                    addOption("-r", "${maxDownloadRate}K")
                }

                if (playlistItem != 0 && downloadPlaylist) {
                    addOption("--playlist-items", playlistItem)
                    if (subdirectoryPlaylistTitle && !videoInfo.playlist.isNullOrEmpty()) {
                    }
//                    addOption("--compat-options", "no-youtube-unavailable-videos")
                } else {
                    addOption("--no-playlist")
                }

                if (aria2c) {
                    enableAria2c()
                } else if (concurrentFragments > 1) {
                    addOption("--concurrent-fragments", concurrentFragments)
                }

                if (extractAudio || videoInfo.vcodec == "none") {
                    addOptionsForAudioDownloads(
                        id = taskId, preferences = downloadPreferences, playlistUrl = playlistUrl,
                    )
                } else {
                    addOptionsForVideoDownloads(downloadPreferences)
                }
                if (markSponsor) {
                    addOption("--sponsorblock-mark", "sponsor")
                    addOption("--embed-chapters")
                } else if (sponsorBlock) {
                    addOption("--sponsorblock-remove", sponsorBlockCategory)
                }

                if (createThumbnail) {
                    addOption("--write-thumbnail")
                    addOption("--convert-thumbnails", "png")
                }
                addOption("-P", staging.absolutePath)
                addOption("-P", "temp:${staging.resolve(".partial").absolutePath}")

                if (videoClips.isNotEmpty()) addOption("--force-keyframes-at-cuts")
                videoClips.forEach {
                    addOption(
                        "--download-sections", "*%d-%d".format(locale = Locale.US, it.start, it.end)
                    )
                }
                if (newTitle.isNotEmpty()) {
                    addCommands(listOf("--replace-in-metadata", "title", ".+", DownloadPolicy.filename(newTitle)))
                }
                if (splitByChapter) {
                    addOption("-o", OUTPUT_TEMPLATE_CHAPTERS)
                    addOption("--split-chapters")
                }

                val output =
                    if (splitByChapter) {
                        OUTPUT_TEMPLATE_SPLIT
                    } else if (videoClips.isEmpty()) {
                        outputTemplate.takeIf { !it.contains('/') && !it.contains('\\') && !it.contains("..") } ?: OUTPUT_TEMPLATE_ID
                    } else {
                        OUTPUT_TEMPLATE_CLIPS
                    }

                addOption("-o", outputBuilder.append(output).toString())
                addOption("--windows-filenames")

            }.runCatching {
                EngineReady.await()
                NativeExecution.execute(
                    request = this, processId = taskId, ticket = ticket, callback = progressCallback, directory = taskDirectory, wifiOnly = wifiOnly
                )
            }.onFailure { return Result.failure(it) }
            CancellationEpoch.check(ticket)
            beforeSave?.invoke()
            return onFinishDownloading(
                ticket = ticket,
                durable = taskDirectory != null,
                preferences = this,
                videoInfo = videoInfo,
                downloadPath = pathBuilder.toString(),
            )
            }
        } catch (failure: Exception) {
            return Result.failure(failure)
        }
    }

    internal fun onFinishDownloading(
        ticket: Long,
        durable: Boolean,
        preferences: DownloadPreferences,
        videoInfo: VideoInfo,
        downloadPath: String,
    ): Result<List<String>> = ScopedDownloads.publish(
        durable = durable,
        ticket = ticket,
        context = context,
        directory = java.io.File(downloadPath),
        audio = preferences.extractAudio || videoInfo.vcodec == "none",
    ).mapCatching { paths ->
        if (preferences.useDownloadArchive) {
            synchronized(this) {
                val archive = context.getArchiveFile()
                val entry = "${(videoInfo.extractor ?: videoInfo.extractorKey).lowercase(Locale.ROOT)} ${videoInfo.id}"
                if (entry !in archive.readLines()) archive.appendText(entry + "\n")
            }
        }
        if (!preferences.privateMode) {
            if (durable) paths.forEach { path ->
                val entry = videoInfo.toDownloadedVideoInfo(videoPath = path)
                DatabaseUtil.recordCompleted(if (preferences.splitByChapter) entry.copy(videoTitle = path.getFileName()) else entry)
            }
            else if (preferences.splitByChapter) insertSplitChapterIntoHistory(videoInfo, paths)
            else insertInfoIntoDownloadHistory(videoInfo, paths)
        }
        paths
    }

    fun reportCommandsDisabled() {
        ToastUtil.makeToast(context.getString(R.string.download_commands_disabled))
    }

    private fun checkIfAv1HardwareAccelerated(): Boolean {
        if (PreferenceUtil.containsKey(AV1_HARDWARE_ACCELERATED)) {
            return AV1_HARDWARE_ACCELERATED.getBoolean()
        } else {
            val res = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                false
            } else {
                MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                    info.supportedTypes.any {
                        it.equals(
                            "video/av01",
                            ignoreCase = true
                        )
                    } && info.isHardwareAccelerated
                }
            }
            AV1_HARDWARE_ACCELERATED.updateBoolean(res)
            return res
        }
    }
}