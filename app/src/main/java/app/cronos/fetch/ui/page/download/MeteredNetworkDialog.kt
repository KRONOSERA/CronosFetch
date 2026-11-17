package app.cronos.fetch.ui.page.download


import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SignalCellularConnectedNoInternet4Bar
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import app.cronos.fetch.R
import app.cronos.fetch.ui.component.BottomButtonShape
import app.cronos.fetch.ui.component.MiddleButtonShape
import app.cronos.fetch.ui.component.SealDialogButtonVariant
import app.cronos.fetch.ui.component.SealDialogVariant
import app.cronos.fetch.ui.component.TopButtonShape

@Composable
@Preview
fun MeteredNetworkDialog(
    onDismissRequest: () -> Unit = {},
    onAllowOnceConfirm: () -> Unit = {},
    onAllowAlwaysConfirm: () -> Unit = {},
) {
    SealDialogVariant(
        onDismissRequest = onDismissRequest,
        icon = {
            Icon(
                imageVector = Icons.Outlined.SignalCellularConnectedNoInternet4Bar,
                contentDescription = null
            )
        },
//        text = {
//            Text(
//                text = stringResource(id = R.string.download_disabled_with_cellular),
//                modifier = Modifier.padding(horizontal = 24.dp)
//            )
//        },
        title = { Text(text = stringResource(id = R.string.download_with_cellular_request)) },
        buttons = {
            SealDialogButtonVariant(
                text = stringResource(id = R.string.allow_always),
                shape = TopButtonShape
            ) {
                onAllowAlwaysConfirm()
            }
            SealDialogButtonVariant(
                text = stringResource(id = R.string.allow_once),
                shape = MiddleButtonShape
            ) {
                onAllowOnceConfirm()
            }
            SealDialogButtonVariant(
                text = stringResource(id = R.string.dont_allow),
                shape = BottomButtonShape
            ) {
                onDismissRequest()
            }
        },
    )
}