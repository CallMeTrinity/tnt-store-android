package fr.antoninpamart.tntstore.ui

import android.content.pm.PackageManager
import android.text.format.Formatter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import fr.antoninpamart.tntstore.R
import fr.antoninpamart.tntstore.data.AppStatus
import fr.antoninpamart.tntstore.data.StoreEntry
import fr.antoninpamart.tntstore.install.InstallReport
import fr.antoninpamart.tntstore.install.InstallStatus
import fr.antoninpamart.tntstore.install.ReportStatus
import fr.antoninpamart.tntstore.ui.theme.Blaze400
import fr.antoninpamart.tntstore.ui.theme.Blaze500
import fr.antoninpamart.tntstore.ui.theme.Coal100
import fr.antoninpamart.tntstore.ui.theme.Coal700
import fr.antoninpamart.tntstore.ui.theme.Coal800
import fr.antoninpamart.tntstore.ui.theme.Coal950
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** La bande de chantier en tête du site. */
@Composable
fun HazardStripe(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(6.dp).background(Coal950).clipToBounds()) {
        val step = 20.dp.toPx()
        var x = -size.height
        while (x < size.width) {
            drawPath(
                Path().apply {
                    moveTo(x, size.height)
                    lineTo(x + size.height, 0f)
                    lineTo(x + size.height + step / 2, 0f)
                    lineTo(x + step / 2, size.height)
                    close()
                },
                Blaze500,
            )
            x += step
        }
    }
}

/** L'en-tête des écrans secondaires. */
@Composable
fun BackBar(onBack: () -> Unit) {
    Column(Modifier.background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        HazardStripe()
        IconButton(onClick = onBack, modifier = Modifier.padding(4.dp)) {
            Icon(painterResource(R.drawable.ic_back), stringResource(R.string.action_back))
        }
    }
}

/** L'icône de l'app installée, ou sa première lettre. */
@Composable
fun AppIcon(entry: StoreEntry, size: Dp, modifier: Modifier = Modifier) {
    val packageManager = LocalContext.current.packageManager
    val icon by produceState<ImageBitmap?>(null, entry.packageName, entry.installed) {
        value = if (entry.installed == null) null else withContext(Dispatchers.IO) {
            try {
                packageManager.getApplicationIcon(entry.packageName).toBitmap(192, 192).asImageBitmap()
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }
    }
    val shape = MaterialTheme.shapes.medium
    Box(modifier.size(size).clip(shape), contentAlignment = Alignment.Center) {
        val bitmap = icon
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, Modifier.size(size))
        } else {
            Box(
                Modifier.size(size).background(Coal800).border(1.dp, Coal700, shape),
                contentAlignment = Alignment.Center,
            ) {
                Text(entry.app.name.take(1).uppercase(), style = MaterialTheme.typography.headlineSmall, color = Blaze400)
            }
        }
    }
}

/** Le bouton principal d'une app, selon son état. */
@Composable
fun PrimaryAction(entry: StoreEntry, actions: EntryActions, modifier: Modifier = Modifier) {
    when (entry.status) {
        AppStatus.UpdateAvailable -> StoreButton(R.string.action_update, modifier) { actions.install(entry) }
        AppStatus.NotInstalled -> StoreButton(R.string.action_install, modifier) { actions.install(entry) }
        AppStatus.UpToDate -> {
            val context = LocalContext.current
            // Rien à ouvrir pour TNT Store lui-même.
            if (entry.packageName != context.packageName) {
                OutlinedButton(
                    onClick = { actions.open(entry) },
                    modifier = modifier,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Coal100),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) { ButtonLabel(R.string.action_open) }
            }
        }
        AppStatus.Unavailable -> Unit
    }
}

@Composable
fun StoreButton(label: Int, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) { ButtonLabel(label) }
}

@Composable
fun ButtonLabel(label: Int) = Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis)

/** L'avancement d'une installation, avec de quoi l'annuler ou la relancer. */
@Composable
fun InstallProgress(entry: StoreEntry, install: InstallStatus, actions: EntryActions, modifier: Modifier = Modifier) {
    if (install is InstallStatus.Failed) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(install.message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StoreButton(R.string.action_retry) { actions.install(entry) }
                if (install.report != null) ReportButton(install.report, install.reportStatus) { actions.report(entry) }
            }
        }
        return
    }
    val label = when (install) {
        InstallStatus.Queued -> stringResource(R.string.status_queued)
        is InstallStatus.Downloading ->
            stringResource(R.string.status_downloading, (install.progress * 100).toInt())
        InstallStatus.Installing -> stringResource(R.string.status_installing)
        is InstallStatus.AwaitingConfirmation -> stringResource(R.string.status_awaiting)
        is InstallStatus.Failed -> return
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            when (install) {
                is InstallStatus.Downloading -> LinearProgressIndicator(
                    progress = { install.progress },
                    modifier = Modifier.fillMaxWidth(),
                    trackColor = Coal700,
                )
                is InstallStatus.AwaitingConfirmation ->
                    StoreButton(R.string.action_confirm) { actions.confirm(install.intent) }
                else -> LinearProgressIndicator(Modifier.fillMaxWidth(), trackColor = Coal700)
            }
        }
        IconButton(onClick = { actions.cancel(entry) }) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_cancel))
        }
    }
}

/** Montre exactement ce qui partira, et n'envoie rien sans accord. */
@Composable
private fun ReportButton(report: InstallReport, status: ReportStatus, onSend: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = true }, enabled = status == ReportStatus.Ready || status == ReportStatus.Failed) {
        ButtonLabel(
            when (status) {
                ReportStatus.Ready -> R.string.action_report
                ReportStatus.Sending -> R.string.report_sending
                ReportStatus.Sent -> R.string.report_sent
                ReportStatus.Failed -> R.string.report_failed
            }
        )
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.report_title), style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.report_text))
                    Text(
                        listOfNotNull(
                            "${report.packageName} ${report.appVersion}",
                            report.error,
                            report.detail,
                            "${report.deviceModel}, API ${report.androidApi}",
                            "TNT Store ${report.storeVersion}",
                        ).joinToString("\n"),
                        style = MaterialTheme.typography.labelMedium,
                        color = Coal100,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    open = false
                    onSend()
                }) { Text(stringResource(R.string.action_send)) }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
fun formatSize(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

fun formatDate(date: Instant?): String = date
    ?.atZone(ZoneId.systemDefault())
    ?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    ?: "—"
