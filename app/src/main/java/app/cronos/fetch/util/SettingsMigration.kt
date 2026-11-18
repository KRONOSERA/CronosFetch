package app.cronos.fetch.util

internal fun migrateDestinations(
    existing: Map<String, *>,
    legacyVideo: String,
    legacyAudio: String,
    legacyTree: String,
    legacyTreeEnabled: Boolean,
): Map<String, Any> {
    val version = existing["schema_version"] as? Int ?: 0
    require(version in 0..1) { "Unsupported destination settings version" }
    val migrated = existing.mapNotNull { (key, value) -> value?.let { key to it } }.toMap().toMutableMap()
    if (version == 0) {
        val tree = legacyTree.takeIf { legacyTreeEnabled && it.startsWith("content://") }.orEmpty()
        migrated.putIfAbsent("video_tree", tree)
        migrated.putIfAbsent("audio_tree", tree)
        migrated.putIfAbsent("legacy_video_directory", legacyVideo)
        migrated.putIfAbsent("legacy_audio_directory", legacyAudio)
        migrated["schema_version"] = 1
    }
    return migrated
}

