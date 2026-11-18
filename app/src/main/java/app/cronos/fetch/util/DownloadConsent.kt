package app.cronos.fetch.util

import android.annotation.SuppressLint
import android.content.Context
import app.cronos.fetch.App

object DownloadConsent {
    private val preferences
        get() = App.context.getSharedPreferences("download_consent_v1", Context.MODE_PRIVATE)

    private val currentMajor: Int
        get() = App.packageInfo.versionName.orEmpty().substringBefore('.').toIntOrNull() ?: -1

    fun isAcknowledged(): Boolean = hasCurrentConsent(
        currentMajor,
        preferences.getInt("major", -1),
        preferences.getLong("acknowledged_at_millis", 0L),
    )

    // KTX edit returns Unit; this path must check the synchronous commit result.
    @SuppressLint("UseKtx")
    fun acknowledge(): Boolean {
        if (currentMajor < 0) return false
        val acknowledgedAt = System.currentTimeMillis()
        return preferences.edit()
            .putInt("major", currentMajor)
            .putLong("acknowledged_at_millis", acknowledgedAt)
            .putLong("acknowledged_major_${currentMajor}_at_millis", acknowledgedAt)
            .commit()
    }
}
