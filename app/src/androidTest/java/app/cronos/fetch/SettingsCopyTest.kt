package app.cronos.fetch

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.cronos.fetch.util.AUDIO_DIRECTORY
import app.cronos.fetch.util.EngineReady
import app.cronos.fetch.util.SDCARD_DOWNLOAD
import app.cronos.fetch.util.SDCARD_URI
import app.cronos.fetch.util.VIDEO_DIRECTORY
import app.cronos.fetch.util.migrateDestinations
import com.tencent.mmkv.MMKV
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsCopyTest {
    @Test fun migrationRunsOnAnActualMmkvBackupWithoutChangingTheOriginal() {
        EngineReady.await()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = MMKV.defaultMMKV()
        source.sync()
        val sourceFile = File(MMKV.getRootDir(), source.mmapID())
        fun digest(file: File): List<Byte> = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).toList()
        val before = digest(sourceFile)
        val videoBefore = source.decodeString(VIDEO_DIRECTORY, "")
        val copyDirectory = File(context.cacheDir, "settings-migration-copy-${UUID.randomUUID()}")
        assertTrue(copyDirectory.mkdirs())
        assertTrue(MMKV.backupOneToDirectory(source.mmapID(), copyDirectory.absolutePath, MMKV.getRootDir()))
        val copy = MMKV.mmkvWithID(source.mmapID(), MMKV.SINGLE_PROCESS_MODE, null, copyDirectory.absolutePath)
        try {
            // Extend the runtime snapshot only in the copy with representative legacy paths.
            copy.encode(VIDEO_DIRECTORY, "/storage/emulated/0/Download/Seal")
            copy.encode(AUDIO_DIRECTORY, "/storage/emulated/0/Music")
            val migrated = migrateDestinations(
                emptyMap<String, Any>(),
                copy.decodeString(VIDEO_DIRECTORY, "").orEmpty(),
                copy.decodeString(AUDIO_DIRECTORY, "").orEmpty(),
                copy.decodeString(SDCARD_URI, "").orEmpty(),
                copy.decodeBool(SDCARD_DOWNLOAD, false),
            )
            assertEquals("/storage/emulated/0/Download/Seal", migrated["legacy_video_directory"])
            assertEquals("/storage/emulated/0/Music", migrated["legacy_audio_directory"])
            assertEquals(1, migrated["schema_version"])
            assertEquals(migrated, migrateDestinations(migrated, "", "", "", false))
        } finally {
            copy.close()
        }
        assertEquals(videoBefore, source.decodeString(VIDEO_DIRECTORY, ""))
        assertEquals(before, digest(sourceFile))
    }
}
