package app.cronos.fetch

import android.annotation.SuppressLint
import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import com.google.android.material.color.DynamicColors
import app.cronos.fetch.util.BundledEngine
import app.cronos.fetch.util.ScopedSettings
import app.cronos.fetch.util.SafeDiagnostics
import app.cronos.fetch.util.EngineReady
import app.cronos.fetch.util.NotificationUtil
import app.cronos.fetch.util.PreferenceUtil.getString
import app.cronos.fetch.util.YT_DLP_VERSION
import com.tencent.mmkv.MMKV
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltAndroidApp
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        MMKV.initialize(this)
        context = applicationContext
        packageInfo = packageManager.run {
            if (Build.VERSION.SDK_INT >= 33) getPackageInfo(
                packageName, PackageManager.PackageInfoFlags.of(0)
            ) else getPackageInfo(packageName, 0)
        }
        applicationScope = CoroutineScope(SupervisorJob())
        DynamicColors.applyToActivitiesIfAvailable(this)

        clipboard = getSystemService()!!
        connectivityManager = getSystemService()!!

        applicationScope.launch((Dispatchers.IO)) {
            try {
                BundledEngine.initialize(this@App)
                FFmpeg.init(this@App)
                Aria2c.init(this@App)
                EngineReady.complete()
            } catch (th: Throwable) {
                EngineReady.complete(th)
                withContext(Dispatchers.Main) {
                    startCrashReportActivity(th)
                }
            }
        }

        ScopedSettings.initialize(this)
        if (Build.VERSION.SDK_INT >= 26) NotificationUtil.createNotificationChannel()


        val existingHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, failure ->
            startCrashReportActivity(failure)
            val redacted = RuntimeException(SafeDiagnostics.error(failure)).apply { stackTrace = emptyArray() }
            existingHandler?.uncaughtException(thread, redacted)
        }
    }

    private fun startCrashReportActivity(th: Throwable) {
        startActivity(Intent(
            this, CrashReportActivity::class.java
        ).setAction("$packageName.error_report").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra("error_report", SafeDiagnostics.redact(getVersionReport() + "\n" + SafeDiagnostics.error(th)))
        })
    }

    companion object {
        lateinit var clipboard: ClipboardManager
        lateinit var applicationScope: CoroutineScope
        lateinit var connectivityManager: ConnectivityManager
        lateinit var packageInfo: PackageInfo

        fun startService() {
            try {
                ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java))
            } catch (_: IllegalStateException) {
                Downloader.cancelDownload()
            }
        }

        fun stopService() {
            context.stopService(Intent(context, DownloadService::class.java))
        }

        fun getVersionReport(): String {
            val versionName = packageInfo.versionName
            val versionCode = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(packageInfo)
            val release = if (Build.VERSION.SDK_INT >= 30) {
                Build.VERSION.RELEASE_OR_CODENAME
            } else {
                Build.VERSION.RELEASE
            }
            return StringBuilder().append("App version: $versionName ($versionCode)\n")
                .append("Device information: Android $release (API ${Build.VERSION.SDK_INT})\n")
                .append("Supported ABIs: ${Build.SUPPORTED_ABIS.contentToString()}\n")
                .append("Yt-dlp version: ${YT_DLP_VERSION.getString()}\n").toString()
        }

        fun isFDroidBuild(): Boolean = packageInfo.versionName.orEmpty().contains("F-Droid")

        @SuppressLint("StaticFieldLeak")
        lateinit var context: Context
    }
}