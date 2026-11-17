package app.cronos.fetch.util

import android.content.Context
import android.util.Log
import app.cronos.fetch.R
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.io.IOException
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
        YoutubeDL.init(context)
        val directory = File(
            context.noBackupFilesDir,
            "${YoutubeDL.baseName}/${YoutubeDL.ytdlpDirName}",
        )
        val engine = directory.resolve(YoutubeDL.ytdlpBin)
        val usingBundledRelease = try {
            if (!engine.isFile || VerifiedEngineFile.sha256(engine) != EXPECTED_HASH) {
                installVerifiedResource(context, directory, engine)
            } else {
                EngineProbe.verify(context, engine)
            }
            true
        } catch (failure: IOException) {
            if (!engine.isFile || engine.length() == 0L) throw failure
            Log.w("BundledEngine", "The existing engine was kept after an install failure.")
            false
        }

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
        check(engine.parentFile == directory)
        VerifiedEngineFile.install(engine, EXPECTED_HASH, validate = { EngineProbe.verify(context, it) }) {
            context.resources.openRawResource(R.raw.ytdlp)
        }
    }
}
