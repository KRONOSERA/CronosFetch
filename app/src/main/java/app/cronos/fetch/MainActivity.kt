package app.cronos.fetch

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.collectAsState
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import app.cronos.fetch.App.Companion.context
import app.cronos.fetch.ui.common.LocalDarkTheme
import app.cronos.fetch.ui.common.LocalDynamicColorSwitch
import app.cronos.fetch.ui.common.SettingsProvider
import app.cronos.fetch.ui.page.HomeEntry
import app.cronos.fetch.ui.page.download.DownloadViewModel
import app.cronos.fetch.ui.theme.SealTheme
import app.cronos.fetch.util.PreferenceUtil
import app.cronos.fetch.util.DownloadPolicy
import app.cronos.fetch.ui.page.download.DownloadNotice
import app.cronos.fetch.util.setLanguage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val downloadViewModel: DownloadViewModel by viewModels()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { v, insets ->
            v.setPadding(0, 0, 0, 0)
            insets
        }
        runBlocking {
            if (Build.VERSION.SDK_INT < 33) {
                setLanguage(PreferenceUtil.getLocaleFromPreference())
            }
        }
        context = this.baseContext
        handleShareIntent(intent)
        setContent {

            val isUrlSharingTriggered =
                downloadViewModel.viewStateFlow.collectAsState().value.isUrlSharingTriggered
            val windowSizeClass = calculateWindowSizeClass(this)
            SettingsProvider(windowWidthSizeClass = windowSizeClass.widthSizeClass) {
                SealTheme(
                    darkTheme = LocalDarkTheme.current.isDarkTheme(),
                    isHighContrastModeEnabled = LocalDarkTheme.current.isHighContrastModeEnabled,
                    isDynamicColorEnabled = LocalDynamicColorSwitch.current,
                ) {
                    DownloadNotice(onExit = ::finish) {
                        HomeEntry(
                            downloadViewModel = downloadViewModel,
                            isUrlShared = isUrlSharingTriggered
                        )
                    }
                }
            }

        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent) {
        val url = runCatching {
            when (intent.action) {
                Intent.ACTION_VIEW -> intent.dataString
                Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
                else -> null
            }
        }.getOrNull() ?: return
        if (DownloadPolicy.accepts(url)) {
            downloadViewModel.updateUrl(url)
        } else {
            Toast.makeText(this, R.string.unsupported_download_url, Toast.LENGTH_SHORT).show()
        }
    }
}
