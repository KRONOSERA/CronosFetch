package app.cronos.fetch.ui.page.settings.interaction

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import app.cronos.fetch.R
import app.cronos.fetch.ui.component.BackButton
import app.cronos.fetch.ui.component.LargeTopAppBar
import app.cronos.fetch.ui.component.PreferenceItem
import app.cronos.fetch.ui.component.PreferenceSubtitle
import app.cronos.fetch.util.DOWNLOAD_TYPE_INITIALIZATION
import app.cronos.fetch.util.PreferenceUtil.getInt
import app.cronos.fetch.util.PreferenceUtil.updateInt
import app.cronos.fetch.util.USE_PREVIOUS_SELECTION

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InteractionPreferencePage(modifier: Modifier = Modifier, onBack: () -> Unit) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var showDownloadTypeDialog by remember { mutableStateOf(false) }
    val initialType by remember(showDownloadTypeDialog) {
        mutableIntStateOf(
            DOWNLOAD_TYPE_INITIALIZATION.getInt()
        )
    }


    Scaffold(modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection), topBar = {
        LargeTopAppBar(
            title = {
                Text(
                    text = stringResource(
                        id = R.string.interface_and_interaction
                    )
                )
            }, scrollBehavior = scrollBehavior, navigationIcon = {
                BackButton(onClick = onBack)
            }
        )
    }) {
        LazyColumn(modifier = Modifier.padding(it)) {
            item {
                PreferenceSubtitle(text = stringResource(id = R.string.settings_before_download))
            }

            item {
                PreferenceItem(
                    title = stringResource(id = R.string.download_type),
                    description = when (initialType) {
                        USE_PREVIOUS_SELECTION -> stringResource(id = R.string.use_previous_selection)
                        else -> stringResource(id = R.string.none)
                    }
                ) {
                    showDownloadTypeDialog = true
                }
            }
        }
    }

    if (showDownloadTypeDialog) {
        DownloadTypeCustomizationDialog(
            onDismissRequest = { showDownloadTypeDialog = false },
            selectedItem = initialType
        ) {
            DOWNLOAD_TYPE_INITIALIZATION.updateInt(it)
            showDownloadTypeDialog = false
        }
    }

}