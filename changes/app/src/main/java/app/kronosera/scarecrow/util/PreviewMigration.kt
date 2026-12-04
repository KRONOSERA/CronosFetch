package app.kronosera.scarecrow.util

import android.content.Context
import android.net.Uri
import app.kronosera.scarecrow.database.objects.DownloadedVideoInfo
import app.kronosera.scarecrow.transfer.TransferQueue
import com.tencent.mmkv.MMKV
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlinx.serialization.json.Json
import org.json.JSONObject

internal object PreviewMigration {
    private val allowed = setOf("mmkv.default", "mmkv.default.crc", "migration.json")
    fun restore(context: Context, uri: Uri) {
        val directory = File(context.cacheDir, "preview-import-" + UUID.randomUUID())
        check(directory.mkdir())
        try {
            val seen = mutableSetOf<String>()
            var bytes = 0L
            ZipInputStream(requireNotNull(context.contentResolver.openInputStream(uri))).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    require(entry.name in allowed && seen.add(entry.name))
                    File(directory, entry.name).outputStream().use { out ->
                        val buffer = ByteArray(16384)
                        while (true) {
                            val count = zip.read(buffer)
                            if (count < 0) break
                            bytes += count
                            require(bytes <= 64L * 1024 * 1024) { "Backup too large" }
                            out.write(buffer, 0, count)
                        }
                    }
                }
            }
            require(seen == allowed)
            val manifest = JSONObject(File(directory, "migration.json").readText())
            require(manifest.getInt("format") == 1 && manifest.getString("package") in setOf("app.kronosera.scarecrow.debug", "app.kronosera.scarecrow.preview", "app.kronosera.scarecrow.preview03"))
            for (name in allowed - "migration.json") {
                val digest = MessageDigest.getInstance("SHA-256").digest(File(directory, name).readBytes()).joinToString("") { "%02x".format(it) }
                require(digest == manifest.getJSONObject("hashes").getString(name))
            }
            val history = Json.decodeFromString<List<DownloadedVideoInfo>>(manifest.getJSONArray("history").toString())
            val settings = manifest.getJSONObject("settings")
            val limit = settings.optInt("limit", 2)
            require(limit in 1..4)
            val copy = MMKV.mmkvWithID("mmkv.default", MMKV.SINGLE_PROCESS_MODE, null, directory.path)
            try { PreferenceUtil.importPreview(copy) } finally { copy.close() }
            val imported = context.getSharedPreferences("preview_migration_paths", Context.MODE_PRIVATE)
            for (row in history) {
                val identity = MessageDigest.getInstance("SHA-256").digest(row.videoPath.toByteArray()).joinToString("") { "%02x".format(it) }
                if (!imported.contains(identity)) {
                    DatabaseUtil.recordCompleted(row.copy(id = 0))
                    check(imported.edit().putBoolean(identity, true).commit())
                }
            }
            if (settings.has("limit")) TransferQueue.setLimit(limit)
            if (settings.has("automatic") || settings.has("unmetered"))
                ComponentUpdates.configure(context, settings.optBoolean("automatic", ComponentUpdates.automatic(context)),
                    settings.optBoolean("unmetered", ComponentUpdates.unmetered(context)))
        } finally { directory.deleteRecursively() }
    }
}
