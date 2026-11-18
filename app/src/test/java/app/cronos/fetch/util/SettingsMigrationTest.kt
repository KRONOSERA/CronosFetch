package app.cronos.fetch.util

import org.junit.Assert.*
import org.junit.Test

class SettingsMigrationTest {
    @Test fun migratesACopyWithoutChangingLegacyData() {
        val original = mapOf<String, Any>("user_setting" to "keep", "schema_version" to 0)
        val snapshot = original.toMap()
        val migrated = migrateDestinations(original.toMap(), "/storage/emulated/0/Download/Seal", "/storage/emulated/0/Music", "content://provider/tree/primary%3ADownload", true)
        assertEquals(snapshot, original)
        assertEquals(1, migrated["schema_version"])
        assertEquals("keep", migrated["user_setting"])
        assertEquals("/storage/emulated/0/Download/Seal", migrated["legacy_video_directory"])
        assertEquals("content://provider/tree/primary%3ADownload", migrated["video_tree"])
        assertEquals(migrated, migrateDestinations(migrated, "new", "new", "", false))
    }
    @Test fun neverTreatsARawPathAsASafGrant() {
        val migrated = migrateDestinations(emptyMap<String, Any>(), "/old/video", "/old/audio", "/storage/old", true)
        assertEquals("", migrated["video_tree"])
        assertEquals("/old/video", migrated["legacy_video_directory"])
    }
    @Test fun preservesExistingDestinationChoice() {
        val original = mapOf("video_tree" to "content://chosen/tree/folder")
        val migrated = migrateDestinations(original, "/old", "/old", "content://legacy/tree/folder", true)
        assertEquals(original["video_tree"], migrated["video_tree"])
    }
    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownFutureSchemaWithoutMutation() {
        migrateDestinations(mapOf("schema_version" to 9), "", "", "", false)
    }
}
