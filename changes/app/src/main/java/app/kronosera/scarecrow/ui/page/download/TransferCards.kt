// Copyright (c) 2026 KRONOSERA. SPDX-License-Identifier: GPL-3.0-or-later
package app.kronosera.scarecrow.ui.page.download

import android.text.format.Formatter
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kronosera.scarecrow.R
import app.kronosera.scarecrow.transfer.*
import app.kronosera.scarecrow.util.FileUtil

@Composable
internal fun TransferLimit() {
    val limit by TransferQueue.limit.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { menu = true }) { Text(stringResource(R.string.queue_limit, limit)) }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            (1..4).forEach { n ->
                DropdownMenuItem(text = { Text(n.toString()) }, onClick = { TransferQueue.setLimit(n); menu = false })
            }
        }
    }
}

@Composable
internal fun ActiveShortcut(open: () -> Unit) {
    val rows by TransferQueue.rows.collectAsStateWithLifecycle()
    val count = rows.count { it.stage == Stage.RUNNING }
    if (count > 0) TextButton(onClick = open) { Text(stringResource(R.string.sc_active_count, count)) }
}

@Composable
internal fun TransfersPage(back: () -> Unit, history: () -> Unit) {
    val rows by TransferQueue.rows.collectAsStateWithLifecycle()
    var failed by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val failures = setOf(Stage.FAILED, Stage.RESTART)
    val visible = rows.filter { if (failed) it.stage in failures else it.stage !in failures && it.stage != Stage.COMPLETE }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = back) { Text(stringResource(R.string.sc_back)) }
            TextButton(onClick = history) { Text(stringResource(R.string.sc_history)) }
        }
        Text(stringResource(R.string.sc_downloads), Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.headlineMedium)
        @Suppress("DEPRECATION")
        TabRow(selectedTabIndex = if (failed) 1 else 0) {
            Tab(selected = !failed, onClick = { failed = false }, text = { Text(stringResource(R.string.sc_active)) })
            Tab(selected = failed, onClick = { failed = true }, text = { Text(stringResource(R.string.sc_failed)) })
        }
        if (!failed) TransferLimit()
        if (visible.isEmpty()) Text(stringResource(if (failed) R.string.sc_no_failed else R.string.sc_no_active), Modifier.padding(vertical = 16.dp))
        androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(visible.size, key = { visible[it].id }) { index -> TransferCard(visible[index]) }
        }
    }
}

@Composable
private fun TransferCard(task: Transfer) {
    val context = LocalContext.current
    OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(task.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            Text(task.description(context), style = MaterialTheme.typography.bodySmall)
            if (task.stage == Stage.RUNNING && task.step == Step.DOWNLOADING && task.percent in 0..100)
                LinearProgressIndicator(progress = { task.percent / 100f }, modifier = Modifier.fillMaxWidth())
            Row {
                task.actions.filter { it != Control.REMOVE }.forEach { action ->
                    TextButton(onClick = {
                        if (action.background) context.sendBroadcast(action.intent(context, task.id))
                        else context.startActivity(action.intent(context, task.id))
                    }) { Text(stringResource(action.label)) }
                }
            }
            if (Control.REMOVE in task.actions) TextButton(onClick = { context.startActivity(Control.REMOVE.intent(context, task.id)) }) {
                Text(stringResource(Control.REMOVE.label), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
