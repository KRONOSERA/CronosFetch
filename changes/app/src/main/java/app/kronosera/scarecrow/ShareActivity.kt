package app.kronosera.scarecrow

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import app.kronosera.scarecrow.ui.common.*
import app.kronosera.scarecrow.ui.page.download.DownloadNotice
import app.kronosera.scarecrow.ui.page.download.MediaSheet
import app.kronosera.scarecrow.ui.theme.ScarecrowTheme
import app.kronosera.scarecrow.util.DownloadPolicy

class ShareActivity : AppCompatActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().split(Regex("\\s+")).firstOrNull(DownloadPolicy::accepts)
        if (intent.action != Intent.ACTION_SEND || url == null) {
            Toast.makeText(this, R.string.unsupported_download_url, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        setContent {
            SettingsProvider(calculateWindowSizeClass(this).widthSizeClass) {
                ScarecrowTheme(darkTheme = LocalDarkTheme.current.isDarkTheme()) {
                    DownloadNotice(onExit = ::finish) { MediaSheet(url, ::finish) }
                }
            }
        }
    }
}
