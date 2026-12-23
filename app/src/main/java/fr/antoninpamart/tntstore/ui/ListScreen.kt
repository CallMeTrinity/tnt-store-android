package fr.antoninpamart.tntstore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.antoninpamart.tntstore.R
import fr.antoninpamart.tntstore.data.AppStatus
import fr.antoninpamart.tntstore.data.StoreEntry
import fr.antoninpamart.tntstore.install.InstallStatus
import fr.antoninpamart.tntstore.ui.theme.Coal100
import fr.antoninpamart.tntstore.ui.theme.Coal400

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    state: UiState,
    actions: EntryActions,
    onRefresh: () -> Unit,
    onUpdateAll: (List<StoreEntry>) -> Unit,
    onSelect: (StoreEntry) -> Unit,
    onAccount: () -> Unit,
) {
    val owners = state.entries.map { it.app.owner }.distinct()
    var selectedOwner by rememberSaveable { mutableStateOf<String?>(null) }
    // Un propriétaire retiré du catalogue ne doit pas laisser une liste vide.
    val owner = selectedOwner?.takeIf { it in owners }
    val entries = if (owner == null) state.entries else state.entries.filter { it.app.owner == owner }

    Scaffold(topBar = { StoreHeader(onAccount) }) { padding ->
        PullToRefreshBox(
            isRefreshing = state.loading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 24.dp + padding.calculateBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.entries.isEmpty()) {
                    if (!state.loading) item { EmptyCatalog(onRefresh) }
                } else {
                    if (state.failed) item { OfflineNotice() }
                    if (owners.size > 1) {
                        item(key = "owners") { OwnerFilter(owners, owner, onSelect = { selectedOwner = it }) }
                    }
                    val updates = entries.filter { it.status == AppStatus.UpdateAvailable }
                    section(R.string.section_updates, updates, state, actions, onSelect, action = {
                        if (updates.size > 1) {
                            TextButton(onClick = { onUpdateAll(updates) }) { ButtonLabel(R.string.update_all) }
                        }
                    })
                    section(
                        R.string.section_installed,
                        entries.filter { it.status == AppStatus.UpToDate },
                        state, actions, onSelect,
                    )
                    section(
                        R.string.section_available,
                        entries.filter {
                            it.status == AppStatus.NotInstalled || it.status == AppStatus.Unavailable
                        },
                        state, actions, onSelect,
                    )
                }
            }
        }
    }
}

@Composable
private fun OwnerFilter(owners: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf(null) + owners) { owner ->
            FilterChip(
                selected = owner == selected,
                onClick = { onSelect(owner) },
                label = { Text(owner ?: stringResource(R.string.all_owners)) },
                shape = MaterialTheme.shapes.small,
                colors = FilterChipDefaults.filterChipColors(
                    labelColor = Coal400,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

private fun LazyListScope.section(
    title: Int,
    entries: List<StoreEntry>,
    state: UiState,
    actions: EntryActions,
    onSelect: (StoreEntry) -> Unit,
    action: @Composable () -> Unit = {},
) {
    if (entries.isEmpty()) return
    item(key = title) {
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(title).uppercase(),
                style = MaterialTheme.typography.headlineSmall,
                color = Coal100,
                modifier = Modifier.weight(1f),
            )
            action()
        }
    }
    items(entries, key = { it.packageName }) { entry ->
        EntryCard(entry, state.installs[entry.packageName], actions, onClick = { onSelect(entry) })
    }
}

@Composable
fun EntryCard(entry: StoreEntry, install: InstallStatus?, actions: EntryActions, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIcon(entry, 48.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    entry.app.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Coal100,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    entry.app.owner,
                    style = MaterialTheme.typography.labelMedium,
                    color = Coal400,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(versionLine(entry), style = MaterialTheme.typography.labelMedium, color = Coal400)
            }
            if (install == null) PrimaryAction(entry, actions)
        }
        if (install != null) InstallProgress(entry, install, actions)
    }
}

@Composable
private fun versionLine(entry: StoreEntry): String {
    val latest = entry.latest?.tag?.removePrefix("v")
    val installed = entry.installed?.let { it.versionName ?: stringResource(R.string.version_unknown) }
    return when (entry.status) {
        AppStatus.UpdateAvailable -> stringResource(R.string.version_change, installed.orEmpty(), latest.orEmpty())
        AppStatus.UpToDate -> installed.orEmpty()
        AppStatus.NotInstalled -> "$latest · ${formatSize(entry.latest!!.apk.size)}"
        AppStatus.Unavailable -> stringResource(R.string.status_unavailable)
    }
}

@Composable
private fun StoreHeader(onAccount: () -> Unit) {
    Column(Modifier.background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        HazardStripe()
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(44.dp).background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "TNT",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.app_name).uppercase(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Coal100,
                )
                Text(
                    stringResource(R.string.tagline),
                    style = MaterialTheme.typography.labelMedium,
                    color = Coal400,
                )
            }
            IconButton(onClick = onAccount) {
                Icon(painterResource(R.drawable.ic_account), stringResource(R.string.account))
            }
        }
    }
}

@Composable
private fun OfflineNotice() {
    Text(
        stringResource(R.string.offline),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun EmptyCatalog(onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.headlineSmall, color = Coal100)
        Text(stringResource(R.string.empty_text), style = MaterialTheme.typography.bodyMedium)
        StoreButton(R.string.action_retry, onClick = onRetry)
    }
}
