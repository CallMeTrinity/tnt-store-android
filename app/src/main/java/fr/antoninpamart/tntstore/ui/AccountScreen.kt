package fr.antoninpamart.tntstore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.antoninpamart.tntstore.R
import fr.antoninpamart.tntstore.account.Device
import fr.antoninpamart.tntstore.data.StoreEntry
import fr.antoninpamart.tntstore.ui.theme.Coal100
import fr.antoninpamart.tntstore.ui.theme.Coal400
import java.time.Instant

@Composable
fun AccountScreen(
    viewModel: AccountViewModel,
    entries: List<StoreEntry>,
    onRestore: (Device) -> Unit,
    onBack: () -> Unit,
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val codeSentTo by viewModel.codeSentTo.collectAsStateWithLifecycle()

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    Scaffold(topBar = { BackBar(onBack) }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                stringResource(R.string.account).uppercase(),
                style = MaterialTheme.typography.headlineLarge,
                color = Coal100,
            )
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.error?.let {
                Text(
                    stringResource(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            val current = session
            val sentTo = codeSentTo
            when {
                current?.token != null -> SignedIn(current.email, state, viewModel, entries, onRestore)
                sentTo != null -> CodeForm(sentTo, state.busy, viewModel)
                else -> EmailForm(current?.email, state.busy, viewModel::requestCode)
            }
        }
    }
}

/** @param expired l'adresse de la session qui vient d'expirer, s'il y en a une. */
@Composable
private fun EmailForm(expired: String?, busy: Boolean, onSubmit: (String) -> Unit) {
    var email by rememberSaveable { mutableStateOf(expired.orEmpty()) }
    val submit = { if (email.isNotBlank() && !busy) onSubmit(email) }

    if (expired != null) {
        Text(stringResource(R.string.account_expired), style = MaterialTheme.typography.bodyMedium)
    } else {
        Text(stringResource(R.string.account_intro), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.account_privacy), style = MaterialTheme.typography.bodyMedium)
    }
    OutlinedTextField(
        value = email,
        onValueChange = { email = it },
        label = { Text(stringResource(R.string.label_email)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { submit() }),
        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.EmailAddress },
    )
    StoreButton(R.string.action_send_code, Modifier.fillMaxWidth(), enabled = email.isNotBlank() && !busy) { submit() }
}

@Composable
private fun CodeForm(email: String, busy: Boolean, viewModel: AccountViewModel) {
    var code by rememberSaveable { mutableStateOf("") }
    val submit = { if (code.length == CODE_LENGTH && !busy) viewModel.login(code) }

    Text(stringResource(R.string.code_sent, email), style = MaterialTheme.typography.bodyMedium)
    OutlinedTextField(
        value = code,
        // Un code collé peut contenir des espaces.
        onValueChange = { text -> code = text.filter { it in '0'..'9' }.take(CODE_LENGTH) },
        label = { Text(stringResource(R.string.label_code)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { submit() }),
        modifier = Modifier.fillMaxWidth(),
    )
    StoreButton(R.string.action_sign_in, Modifier.fillMaxWidth(), enabled = code.length == CODE_LENGTH && !busy) {
        submit()
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = {
            code = ""
            viewModel.requestCode(email)
        }, enabled = !busy) { ButtonLabel(R.string.action_resend) }
        TextButton(onClick = viewModel::changeEmail, enabled = !busy) { ButtonLabel(R.string.action_change_email) }
    }
}

@Composable
private fun SignedIn(
    email: String,
    state: AccountUiState,
    viewModel: AccountViewModel,
    entries: List<StoreEntry>,
    onRestore: (Device) -> Unit,
) {
    var confirmDeletion by rememberSaveable { mutableStateOf(false) }

    Text(email, style = MaterialTheme.typography.labelMedium, color = Coal100)
    state.devices?.let { devices ->
        Text(
            stringResource(R.string.devices).uppercase(),
            style = MaterialTheme.typography.headlineSmall,
            color = Coal100,
            modifier = Modifier.padding(top = 10.dp),
        )
        // Ce téléphone d'abord, puis les plus récents (ordre de l'API).
        devices.sortedByDescending { it.id == viewModel.deviceId }.forEach { device ->
            DeviceCard(
                device,
                isThisDevice = device.id == viewModel.deviceId,
                missing = missingApps(device, entries).size,
                busy = state.busy,
                onRestore = { onRestore(device) },
                onRemove = { viewModel.removeDevice(device.id) },
            )
        }
        if (devices.none { it.id != viewModel.deviceId }) {
            Text(stringResource(R.string.no_other_device), style = MaterialTheme.typography.bodyMedium)
        }
    }

    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = viewModel::logout, enabled = !state.busy) { ButtonLabel(R.string.action_sign_out) }
        TextButton(onClick = { confirmDeletion = true }, enabled = !state.busy) {
            ButtonLabel(R.string.action_delete_account)
        }
    }

    if (confirmDeletion) {
        AlertDialog(
            onDismissRequest = { confirmDeletion = false },
            title = {
                Text(stringResource(R.string.delete_account_title), style = MaterialTheme.typography.headlineSmall)
            },
            text = { Text(stringResource(R.string.delete_account_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeletion = false
                    viewModel.deleteAccount()
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeletion = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun DeviceCard(
    device: Device,
    isThisDevice: Boolean,
    missing: Int,
    busy: Boolean,
    onRestore: () -> Unit,
    onRemove: () -> Unit,
) {
    Card {
        Text(device.name, style = MaterialTheme.typography.titleMedium, color = Coal100)
        val date = formatDate(runCatching { Instant.parse(device.updatedAt) }.getOrNull())
        Text(
            pluralStringResource(R.plurals.device_apps, device.apps.size, device.apps.size, date),
            style = MaterialTheme.typography.labelMedium,
            color = Coal400,
        )
        if (isThisDevice) {
            Text(
                stringResource(R.string.this_device),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        } else {
            if (missing == 0) {
                Text(stringResource(R.string.nothing_to_restore), style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (missing > 0) StoreButton(R.string.action_restore, enabled = !busy, onClick = onRestore)
                TextButton(onClick = onRemove, enabled = !busy) { ButtonLabel(R.string.action_remove) }
            }
        }
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

private const val CODE_LENGTH = 6
