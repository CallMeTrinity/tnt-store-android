package fr.antoninpamart.tntstore.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.antoninpamart.tntstore.TntStoreApp
import fr.antoninpamart.tntstore.account.AccountRepository
import fr.antoninpamart.tntstore.data.AppStatus
import fr.antoninpamart.tntstore.data.StoreEntry
import fr.antoninpamart.tntstore.data.StoreRepository
import fr.antoninpamart.tntstore.install.InstallStatus
import fr.antoninpamart.tntstore.install.Installer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

data class UiState(
    val entries: List<StoreEntry> = emptyList(),
    val installs: Map<String, InstallStatus> = emptyMap(),
    val loading: Boolean = true,
    val failed: Boolean = false,
)

/**
 * Fait le lien entre les écrans et les données. Contrairement à un écran, un
 * ViewModel survit à la rotation du téléphone.
 */
class StoreViewModel(
    private val repository: StoreRepository,
    private val installer: Installer,
    private val account: AccountRepository,
    private val ownPackage: String,
) : ViewModel() {

    val state: StateFlow<UiState> = combine(repository.state, installer.statuses) { store, installs ->
        UiState(store.entries, installs, store.loading, store.failed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    /** À chaque retour dans l'app : une app a pu être installée ou retirée ailleurs. */
    fun onResume() {
        repository.refreshInstalled()
        viewModelScope.launch {
            repository.refresh(maxAgeMillis = 2 * 60 * 1000)
            // Rattrape un envoi raté, par exemple hors ligne.
            account.sync()
        }
    }

    fun refresh() {
        viewModelScope.launch { repository.refresh() }
    }

    fun install(entry: StoreEntry) {
        entry.latest?.let { installer.install(entry.packageName, it) }
    }

    fun installAll(entries: List<StoreEntry>) = entries.forEach(::install)

    fun updateAll() {
        val updates = state.value.entries.filter { it.status == AppStatus.UpdateAvailable }
        // TNT Store en dernier : sa mise à jour le ferme, et stopperait les autres.
        val (self, others) = updates.partition { it.packageName == ownPackage }
        viewModelScope.launch {
            others.mapNotNull { entry -> entry.latest?.let { installer.install(entry.packageName, it) } }.joinAll()
            self.forEach(::install)
        }
    }

    fun cancel(entry: StoreEntry) = installer.cancel(entry.packageName)

    fun report(entry: StoreEntry) = installer.report(entry.packageName)

    fun setBeta(entry: StoreEntry, enabled: Boolean) = repository.setBeta(entry.packageName, enabled)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as TntStoreApp
                StoreViewModel(app.repository, app.installer, app.account, app.packageName)
            }
        }
    }
}
