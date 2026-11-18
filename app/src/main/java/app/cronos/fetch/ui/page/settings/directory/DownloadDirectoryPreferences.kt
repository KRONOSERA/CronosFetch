package app.cronos.fetch.ui.page.settings.directory

import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import app.cronos.fetch.R
import app.cronos.fetch.ui.component.BackButton
import app.cronos.fetch.ui.component.LargeTopAppBar
import app.cronos.fetch.ui.component.PreferenceInfo
import app.cronos.fetch.ui.component.PreferenceItem
import app.cronos.fetch.util.ScopedSettings
import app.cronos.fetch.util.ToastUtil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadDirectoryPreferences(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var audio by rememberSaveable { mutableStateOf(false) }
    var videoTree by remember { mutableStateOf(ScopedSettings.tree(context, false)) }
    var audioTree by remember { mutableStateOf(ScopedSettings.tree(context, true)) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
                ScopedSettings.selectTree(context, audio, uri)
                videoTree = ScopedSettings.tree(context, false)
                audioTree = ScopedSettings.tree(context, true)
            }.onFailure { ToastUtil.makeToast(resources.getString(R.string.permission_denied)) }
        }
    }
    val behavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val defaultFolder = stringResource(if (Build.VERSION.SDK_INT >= 29) R.string.shared_downloads else R.string.app_downloads)
    Scaffold(topBar = {
        LargeTopAppBar(
            title = { Text(stringResource(R.string.download_directory)) },
            navigationIcon = { BackButton(onNavigateBack) },
            scrollBehavior = behavior,
        )
    }) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            item { PreferenceInfo(text = stringResource(R.string.scoped_storage_description)) }
            item {
                PreferenceItem(
                    title = stringResource(R.string.video_directory),
                    description = videoTree.ifEmpty { defaultFolder },
                    icon = Icons.Outlined.Folder,
                ) { audio = false; picker.launch(null) }
            }
            item {
                PreferenceItem(
                    title = stringResource(R.string.audio_directory),
                    description = audioTree.ifEmpty { defaultFolder },
                    icon = Icons.Outlined.Folder,
                ) { audio = true; picker.launch(null) }
            }
            item {
                PreferenceItem(
                    title = stringResource(R.string.reset_download_folders),
                    icon = Icons.Outlined.RestartAlt,
                ) {
                    ScopedSettings.selectTree(context, false, null)
                    ScopedSettings.selectTree(context, true, null)
                    videoTree = ""
                    audioTree = ""
                }
            }
        }
    }
}
