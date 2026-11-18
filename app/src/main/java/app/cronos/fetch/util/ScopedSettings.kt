package app.cronos.fetch.util

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Build
import app.cronos.fetch.util.PreferenceUtil.getBoolean
import app.cronos.fetch.util.PreferenceUtil.getString

object ScopedSettings {
    private fun preferences(context: Context) =
        context.getSharedPreferences("download_destinations_v1", Context.MODE_PRIVATE)

    // KTX edit returns Unit; this path must check the synchronous commit result.
    @SuppressLint("UseKtx")
    fun initialize(context: Context) {
        val prefs = preferences(context)
        if (prefs.getInt("schema_version", 0) == 1) return
        val migrated = migrateDestinations(
            prefs.all,
            VIDEO_DIRECTORY.getString(),
            AUDIO_DIRECTORY.getString(),
            SDCARD_URI.getString(),
            SDCARD_DOWNLOAD.getBoolean(),
        )
        val editor = prefs.edit()
        // Existing fields and legacy MMKV keys are retained.
        migrated.forEach { (key, value) ->
            when (value) {
                is String -> editor.putString(key, value)
                is Int -> editor.putInt(key, value)
            }
        }
        check(editor.commit()) { "Cannot save destination settings" }
    }

    fun tree(context: Context, audio: Boolean): String =
        preferences(context).getString(if (audio) "audio_tree" else "video_tree", "").orEmpty()

    // KTX edit returns Unit; this path must check the synchronous commit result.
    @SuppressLint("UseKtx")
    fun selectTree(context: Context, audio: Boolean, uri: Uri?) {
        val value = uri?.toString().orEmpty()
        require(value.isEmpty() || uri?.scheme == "content")
        val prefs = preferences(context)
        val editor = prefs.edit().putString(if (audio) "audio_tree" else "video_tree", value)
        if (Build.VERSION.SDK_INT < 29 && value.isNotEmpty()) {
            val other = if (audio) "video_tree" else "audio_tree"
            if (prefs.getString(other, "").isNullOrEmpty()) editor.putString(other, value)
        }
        check(editor.commit())
    }
}
