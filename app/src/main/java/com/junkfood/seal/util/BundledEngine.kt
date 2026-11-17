package com.junkfood.seal.util

import android.content.Context
import android.util.Log
import com.junkfood.seal.R
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Installs the engine resource from the signed APK into the wrapper's private directory. */
object BundledEngine {
    const val RELEASE = "2026.10.26"
    private const val EXPECTED_HASH =
        "e51e69e89489f199530f13d32a4342da3ddb2cf34842f364603a066db05afbf3"

    private val engineVersion = MutableStateFlow<String?>(null)
    val version = engineVersion.asStateFlow()

    @Synchronized
    fun initialize(context: Context) {
        if (engineVersion.value != null) return
        val directory = File(
            context.noBackupFilesDir,
            "${YoutubeDL.baseName}/${YoutubeDL.ytdlpDirName}",
        )
        val engine = directory.resolve(YoutubeDL.ytdlpBin)
        val usingBundledRelease = try {
            if (!engine.isFile || engine.sha256() != EXPECTED_HASH) {
                installVerifiedResource(context, directory, engine)
            }
            true
        } catch (failure: IOException) {
            if (!engine.isFile || engine.length() == 0L) throw failure
            Log.w("BundledEngine", "The existing engine was kept after an install failure.")
            false
        }

        YoutubeDL.init(context)
        engineVersion.value = if (usingBundledRelease) {
            RELEASE
        } else {
            val request = YoutubeDLRequest(emptyList()).apply { addOption("--version") }
            YoutubeDL.getInstance().execute(request).out.trim()
                .takeIf { it.matches(Regex("[0-9]{4}\\.[0-9]{2}\\.[0-9]{2}(?:\\.[0-9]+)?")) }
        }
        engineVersion.value?.let { PreferenceUtil.encodeString(YT_DLP_VERSION, it) }
    }

    private fun installVerifiedResource(context: Context, directory: File, engine: File) {
        if (!directory.mkdirs() && !directory.isDirectory) {
            throw IOException("Cannot create the engine directory")
        }
        val staged = File.createTempFile("yt-dlp-", ".tmp", directory)
        try {
            context.resources.openRawResource(R.raw.ytdlp).use { input ->
                FileOutputStream(staged).use { output ->
                    input.copyTo(output)
                    output.fd.sync()
                }
            }
            if (staged.sha256() != EXPECTED_HASH) {
                throw IOException("The bundled engine checksum did not match")
            }
            // The temporary file and the live engine are on the same filesystem.
            if (!staged.renameTo(engine)) throw IOException("Cannot replace the engine")
        } finally {
            staged.delete()
        }
    }

    private fun File.sha256(): String {
        val digest = MessageDigest.getInstance("SHA-256")
        inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var count = input.read(buffer)
            while (count != -1) {
                digest.update(buffer, 0, count)
                count = input.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
