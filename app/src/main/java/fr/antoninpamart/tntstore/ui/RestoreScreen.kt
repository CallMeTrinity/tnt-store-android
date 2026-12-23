package fr.antoninpamart.tntstore.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fr.antoninpamart.tntstore.R
import fr.antoninpamart.tntstore.account.Device
import fr.antoninpamart.tntstore.data.AppStatus
import fr.antoninpamart.tntstore.data.StoreEntry
import fr.antoninpamart.tntstore.ui.theme.Coal100

/** Les apps de l'autre téléphone qu'on peut installer sur celui-ci. */
fun missingApps(device: Device, entries: List<StoreEntry>): List<StoreEntry> =
    savedEntries(device, entries).filter { it.status == AppStatus.NotInstalled }

private fun savedEntries(device: Device, entries: List<StoreEntry>): List<StoreEntry> {
    val saved = device.apps.mapTo(mutableSetOf()) { it.packageName }
    return entries.filter { it.packageName in saved }
}

@Composable
fun RestoreScreen(
    device: Device?,
    state: UiState,
    actions: EntryActions,
    onInstallAll: (List<StoreEntry>) -> Unit,
    onSelect: (StoreEntry) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(topBar = { BackBar(onBack) }) { padding ->
        // Absent si Android a fermé l'app entre-temps : la liste se recharge.
        if (device == null) return@Scaffold
        val entries = savedEntries(device, state.entries)
        val missing = missingApps(device, state.entries)
        val gone = device.apps.size - entries.size
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = 24.dp + padding.calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(device.name.uppercase(), style = MaterialTheme.typography.headlineLarge, color = Coal100)
                    if (missing.isEmpty()) {
                        Text(stringResource(R.string.restore_done), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text(stringResource(R.string.restore_text), style = MaterialTheme.typography.bodyMedium)
                        // Celles qui sont déjà en cours gardent leur propre bouton d'annulation.
                        val waiting = missing.filter { it.packageName !in state.installs }
                        if (waiting.isNotEmpty()) {
                            StoreButton(R.string.action_install_all, Modifier.fillMaxWidth()) { onInstallAll(waiting) }
                        }
                    }
                    if (gone > 0) {
                        Text(stringResource(R.string.restore_gone, gone), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            items(entries, key = { it.packageName }) { entry ->
                EntryCard(entry, state.installs[entry.packageName], actions, onClick = { onSelect(entry) })
            }
        }
    }
}
