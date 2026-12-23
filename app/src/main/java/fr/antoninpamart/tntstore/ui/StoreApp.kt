package fr.antoninpamart.tntstore.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import fr.antoninpamart.tntstore.R
import fr.antoninpamart.tntstore.data.StoreEntry
import kotlinx.serialization.Serializable

// Les routes, comme dans vue-router, mais vérifiées à la compilation.
@Serializable
private data object ListRoute

@Serializable
private data class DetailRoute(val packageName: String)

@Serializable
private data object AccountRoute

@Serializable
private data class RestoreRoute(val deviceId: String)

/** Ce qu'un écran peut demander pour une app. */
class EntryActions(
    val install: (StoreEntry) -> Unit,
    val cancel: (StoreEntry) -> Unit,
    val report: (StoreEntry) -> Unit,
    val setBeta: (StoreEntry, Boolean) -> Unit,
    val confirm: (Intent) -> Unit,
    val open: (StoreEntry) -> Unit,
    val uninstall: (StoreEntry) -> Unit,
)

@Composable
fun StoreApp(
    viewModel: StoreViewModel = viewModel(factory = StoreViewModel.Factory),
    accountViewModel: AccountViewModel = viewModel(factory = AccountViewModel.Factory),
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    var askInstallPermission by rememberSaveable { mutableStateOf(false) }

    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    AskNotificationPermission()

    // Mieux vaut demander l'autorisation avant de télécharger 80 Mo qu'après.
    fun withInstallPermission(action: () -> Unit) {
        if (context.packageManager.canRequestPackageInstalls()) action() else askInstallPermission = true
    }

    val actions = EntryActions(
        install = { withInstallPermission { viewModel.install(it) } },
        cancel = viewModel::cancel,
        report = viewModel::report,
        setBeta = viewModel::setBeta,
        confirm = context::tryStart,
        open = { entry ->
            context.packageManager.getLaunchIntentForPackage(entry.packageName)?.let(context::tryStart)
        },
        uninstall = { context.tryStart(Intent(Intent.ACTION_DELETE, "package:${it.packageName}".toUri())) },
    )

    val showDetail = { entry: StoreEntry ->
        navController.navigate(DetailRoute(entry.packageName)) { launchSingleTop = true }
    }

    NavHost(navController, startDestination = ListRoute) {
        composable<ListRoute> {
            ListScreen(
                state = state,
                actions = actions,
                onRefresh = viewModel::refresh,
                onUpdateAll = { updates -> withInstallPermission { viewModel.updateAll(updates) } },
                onSelect = showDetail,
                onAccount = { navController.navigate(AccountRoute) { launchSingleTop = true } },
            )
        }
        composable<DetailRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<DetailRoute>()
            DetailScreen(
                entry = state.entries.find { it.packageName == route.packageName },
                install = state.installs[route.packageName],
                actions = actions,
                onBack = { navController.popBackStack() },
            )
        }
        composable<AccountRoute> {
            AccountScreen(
                viewModel = accountViewModel,
                entries = state.entries,
                onRestore = { navController.navigate(RestoreRoute(it.id)) { launchSingleTop = true } },
                onBack = { navController.popBackStack() },
            )
        }
        composable<RestoreRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<RestoreRoute>()
            val account by accountViewModel.state.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { if (account.devices == null) accountViewModel.refresh() }
            RestoreScreen(
                device = account.devices?.find { it.id == route.deviceId },
                state = state,
                actions = actions,
                onInstallAll = { entries -> withInstallPermission { viewModel.installAll(entries) } },
                onSelect = showDetail,
                onBack = { navController.popBackStack() },
            )
        }
    }

    if (askInstallPermission) {
        AlertDialog(
            onDismissRequest = { askInstallPermission = false },
            title = { Text(stringResource(R.string.permission_title), style = MaterialTheme.typography.headlineSmall) },
            text = { Text(stringResource(R.string.permission_text)) },
            confirmButton = {
                TextButton(onClick = {
                    askInstallPermission = false
                    context.tryStart(
                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
                    )
                }) { Text(stringResource(R.string.permission_open)) }
            },
            dismissButton = {
                TextButton(onClick = { askInstallPermission = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

/** Une seule demande, au premier lancement. Avant Android 13, elle est inutile. */
@Composable
private fun AskNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    var asked by rememberSaveable { mutableStateOf(false) }
    // Android n'affiche plus rien si l'utilisateur a déjà refusé deux fois.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (!asked) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private fun Context.tryStart(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Aucun écran ne sait répondre : rien à ouvrir.
    }
}
