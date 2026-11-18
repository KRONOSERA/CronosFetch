package app.cronos.fetch.ui.page.download

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import app.cronos.fetch.R
import app.cronos.fetch.util.DownloadConsent

@Composable
fun DownloadNotice(onExit: () -> Unit, content: @Composable () -> Unit) {
    var acknowledged by remember { mutableStateOf(DownloadConsent.isAcknowledged()) }
    var saveFailed by remember { mutableStateOf(false) }
    if (acknowledged) {
        content()
        return
    }
    AlertDialog(
        onDismissRequest = onExit,
        title = { Text(stringResource(R.string.download_notice_title)) },
        text = { Text(modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()), text = stringResource(if (saveFailed) R.string.download_notice_save_failed else R.string.download_notice_body)) },
        confirmButton = {
            TextButton(onClick = {
                acknowledged = DownloadConsent.acknowledge()
                saveFailed = !acknowledged
            }) { Text(stringResource(R.string.download_notice_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onExit) { Text(stringResource(R.string.download_notice_exit)) }
        },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    )
}
