package fr.antoninpamart.tntstore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.antoninpamart.tntstore.R
import fr.antoninpamart.tntstore.data.AppStatus
import fr.antoninpamart.tntstore.data.Release
import fr.antoninpamart.tntstore.data.StoreEntry
import fr.antoninpamart.tntstore.install.InstallStatus
import fr.antoninpamart.tntstore.ui.theme.Coal100
import fr.antoninpamart.tntstore.ui.theme.Coal400

@Composable
fun DetailScreen(entry: StoreEntry?, install: InstallStatus?, actions: EntryActions, onBack: () -> Unit) {
    Scaffold(
        topBar = { BackBar(onBack) },
    ) { padding ->
        // Absente le temps du chargement, ou retirée du catalogue entre-temps.
        if (entry == null) return@Scaffold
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
            item { Summary(entry, install, actions) }
            if (entry.releases.isNotEmpty()) {
                item {
                    Text(
                        stringResource(R.string.versions).uppercase(),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Coal100,
                        modifier = Modifier.padding(top = 18.dp),
                    )
                }
                itemsIndexed(entry.releases, key = { _, release -> release.tag }) { _, release ->
                    ReleaseCard(release, initiallyOpen = release == entry.latest)
                }
            }
        }
    }
}

@Composable
private fun Summary(entry: StoreEntry, install: InstallStatus?, actions: EntryActions) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(entry, 72.dp)
            Text(entry.app.name.uppercase(), style = MaterialTheme.typography.headlineLarge, color = Coal100)
        }
        if (entry.app.description.isNotEmpty()) {
            Text(entry.app.description, style = MaterialTheme.typography.bodyMedium)
        }

        val installed = entry.installed
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Fact(R.string.label_owner, entry.app.owner)
            Fact(
                R.string.label_installed,
                if (installed == null) stringResource(R.string.not_installed)
                else installed.versionName ?: stringResource(R.string.version_unknown),
            )
            entry.latest?.let {
                Fact(R.string.label_latest, it.tag.removePrefix("v"))
                Fact(R.string.label_size, formatSize(it.apk.size))
                Fact(R.string.label_date, formatDate(it.date))
            }
        }

        if (install != null) {
            InstallProgress(entry, install, actions)
        } else {
            if (entry.status == AppStatus.Unavailable) {
                Text(stringResource(R.string.status_unavailable), style = MaterialTheme.typography.bodyMedium)
            }
            PrimaryAction(entry, actions, Modifier.fillMaxWidth())
        }
        if (entry.status == AppStatus.UpdateAvailable && entry.packageName == LocalContext.current.packageName) {
            Text(stringResource(R.string.self_update_notice), style = MaterialTheme.typography.bodyMedium)
        }

        BetaSwitch(entry, onChange = { actions.setBeta(entry, it) })

        val uriHandler = LocalUriHandler.current
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                uriHandler.openUri("https://github.com/${entry.app.owner}/${entry.app.repo}")
            }) { ButtonLabel(R.string.action_github) }
            if (installed != null) {
                TextButton(onClick = { actions.uninstall(entry) }) { ButtonLabel(R.string.action_uninstall) }
            }
        }
    }
}

@Composable
private fun BetaSwitch(entry: StoreEntry, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(entry.beta, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.beta_title), style = MaterialTheme.typography.titleMedium, color = Coal100)
            // Android refuse de revenir en arrière : la bêta installée reste en place.
            val ahead = !entry.beta && entry.runsPrerelease
            Text(
                stringResource(if (ahead) R.string.beta_leaving else R.string.beta_text),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Switch(checked = entry.beta, onCheckedChange = null)
    }
}

@Composable
private fun Fact(label: Int, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, color = Coal400)
        Text(value, style = MaterialTheme.typography.labelMedium, color = Coal100)
    }
}

@Composable
private fun ReleaseCard(release: Release, initiallyOpen: Boolean) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    val shape = MaterialTheme.shapes.medium
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(release.tag, style = MaterialTheme.typography.titleMedium, color = Coal100)
                if (release.prerelease) {
                    Text(
                        stringResource(R.string.prerelease),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            Text(formatDate(release.date), style = MaterialTheme.typography.labelMedium, color = Coal400)
            Icon(
                painterResource(R.drawable.ic_expand),
                contentDescription = null,
                tint = Coal400,
                modifier = Modifier.rotate(if (open) 180f else 0f),
            )
        }
        if (open) {
            Markdown(
                release.notes.ifBlank { stringResource(R.string.no_notes) },
                Modifier.padding(start = 14.dp, end = 14.dp, bottom = 16.dp),
            )
        }
    }
}
