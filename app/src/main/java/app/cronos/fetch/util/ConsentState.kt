package app.cronos.fetch.util

internal fun hasCurrentConsent(currentMajor: Int, storedMajor: Int, acknowledgedAt: Long): Boolean =
    currentMajor >= 0 && storedMajor == currentMajor && acknowledgedAt > 0L

