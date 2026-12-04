// Modifications Copyright (c) 2026 KRONOSERA
// 2026-11-22: Show the Scarecrow identity, build details, maintainer links and licenses.

package app.kronosera.scarecrow.ui.page.settings.about

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import app.kronosera.scarecrow.App
import app.kronosera.scarecrow.R
import app.kronosera.scarecrow.ui.component.BackButton
import app.kronosera.scarecrow.ui.component.LargeTopAppBar
import app.kronosera.scarecrow.ui.component.PreferenceItem
import app.kronosera.scarecrow.util.ClipboardAccess
import app.kronosera.scarecrow.util.ToastUtil

internal const val MAINTAINER_PROFILE = "https://github.com/KRONOSERA"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutPage(onNavigateBack: () -> Unit) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val uriHandler = LocalUriHandler.current
    var showLicenses by rememberSaveable { mutableStateOf(false) }

    fun openLink(url: String) {
        try {
            uriHandler.openUri(url)
        } catch (_: IllegalArgumentException) {
            ToastUtil.makeToast(R.string.about_link_unavailable)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.about)) },
                navigationIcon = { BackButton(onNavigateBack) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { insets ->
        LazyColumn(modifier = Modifier.padding(insets).testTag("about_list")) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp).clip(MaterialTheme.shapes.extraLarge)
                        .background(MaterialTheme.colorScheme.primaryContainer).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Image(
                        painterResource(R.drawable.scarecrow_artwork),
                        contentDescription = null,
                        modifier = Modifier.size(80.dp).clip(MaterialTheme.shapes.large),
                    )
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(stringResource(R.string.about_byline), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            item {
                PreferenceItem(
                    title = stringResource(R.string.version),
                    description = stringResource(
                        R.string.about_build_details,
                        App.packageInfo.versionName.orEmpty(),
                        PackageInfoCompat.getLongVersionCode(App.packageInfo),
                        stringResource(R.string.build_date_utc),
                    ),
                    icon = Icons.Outlined.Info,
                    onClickLabel = stringResource(R.string.about_copy_details),
                ) {
                    ClipboardAccess.setText(AnnotatedString(App.getVersionReport()))
                    ToastUtil.makeToast(R.string.info_copied)
                }
            }
            item { AboutSection(stringResource(R.string.about_features), stringResource(R.string.about_features_body)) }
            item {
                PreferenceItem(title = stringResource(R.string.about_changes), icon = Icons.Outlined.Description) {
                    openLink("$MAINTAINER_PROFILE/CronosFetch/releases")
                }
            }
            item { AboutSection(stringResource(R.string.about_maintainer), stringResource(R.string.about_maintainer_body)) }
            item {
                PreferenceItem(
                    title = stringResource(R.string.about_contact),
                    description = "github.com/KRONOSERA",
                    icon = Icons.Outlined.Person,
                ) { openLink(MAINTAINER_PROFILE) }
            }
            item {
                PreferenceItem(
                    title = stringResource(R.string.about_repositories),
                    icon = Icons.Outlined.Folder,
                ) { openLink("$MAINTAINER_PROFILE/CronosFetch") }
            }
            item {
                PreferenceItem(
                    title = stringResource(R.string.about_licenses),
                    description = stringResource(R.string.about_upstream_credit),
                    icon = Icons.Outlined.Description,
                ) { showLicenses = true }
            }
        }
    }
    if (showLicenses) {
        OpenSourceLicensesDialog(onDismiss = { showLicenses = false }, onOpenLink = ::openLink)
    }
}

@Composable
private fun AboutSection(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
