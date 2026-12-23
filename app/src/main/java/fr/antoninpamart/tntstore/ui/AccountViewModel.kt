package fr.antoninpamart.tntstore.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.antoninpamart.tntstore.R
import fr.antoninpamart.tntstore.TntStoreApp
import fr.antoninpamart.tntstore.account.AccountRepository
import fr.antoninpamart.tntstore.account.ApiException
import fr.antoninpamart.tntstore.account.Device
import fr.antoninpamart.tntstore.account.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccountUiState(
    /** `null` tant qu'ils ne sont pas chargés. */
    val devices: List<Device>? = null,
    val busy: Boolean = false,
    val error: Int? = null,
)

class AccountViewModel(
    private val account: AccountRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    val session: StateFlow<Session?> = account.session
    val deviceId: String = account.deviceId

    private val _state = MutableStateFlow(AccountUiState())
    val state: StateFlow<AccountUiState> = _state.asStateFlow()

    /**
     * L'adresse qui attend un code. Conservée même si Android ferme l'app
     * pendant que l'utilisateur lit ses emails.
     */
    val codeSentTo: StateFlow<String?> = savedState.getStateFlow(CODE_SENT_TO, null)

    fun requestCode(email: String) = run {
        account.requestCode(email.trim())
        savedState[CODE_SENT_TO] = email.trim()
    }

    fun login(code: String) = run(unauthorized = R.string.error_code) {
        account.login(codeSentTo.value.orEmpty(), code)
        savedState[CODE_SENT_TO] = null
        load()
    }

    fun changeEmail() {
        savedState[CODE_SENT_TO] = null
        _state.update { it.copy(error = null) }
    }

    fun refresh() {
        if (session.value?.token != null) run { load() }
    }

    fun removeDevice(id: String) = run {
        account.removeDevice(id)
        load()
    }

    fun logout() = run {
        account.logout()
        _state.update { it.copy(devices = null) }
    }

    fun deleteAccount() = run {
        account.deleteAccount()
        _state.update { it.copy(devices = null) }
    }

    private suspend fun load() {
        // Ce téléphone doit déjà figurer dans la liste affichée.
        account.sync()
        val devices = account.devices()
        _state.update { it.copy(devices = devices) }
    }

    /**
     * Une action à la fois, avec son indicateur d'attente et son message d'erreur.
     *
     * @param unauthorized inutile si la session a expiré : l'écran l'explique déjà.
     */
    private fun run(unauthorized: Int? = null, action: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                action()
            } catch (e: ApiException) {
                _state.update { it.copy(error = message(e.code, unauthorized)) }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    private fun message(code: Int?, unauthorized: Int?): Int? = when (code) {
        null -> R.string.error_network
        401 -> unauthorized
        422 -> R.string.error_email
        429 -> R.string.error_too_many
        else -> R.string.error_server
    }

    companion object {
        private const val CODE_SENT_TO = "codeSentTo"

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as TntStoreApp
                AccountViewModel(app.account, createSavedStateHandle())
            }
        }
    }
}
