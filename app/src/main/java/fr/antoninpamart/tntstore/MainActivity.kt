package fr.antoninpamart.tntstore

import android.content.ActivityNotFoundException
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import fr.antoninpamart.tntstore.ui.StoreApp
import fr.antoninpamart.tntstore.ui.theme.TNTStoreTheme
import kotlinx.coroutines.launch

/** Le seul point d'entrée visible. Les écrans sont des fonctions Compose. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(SystemBarStyle.dark(transparent), SystemBarStyle.dark(transparent))
        openConfirmations()
        setContent {
            TNTStoreTheme { StoreApp() }
        }
    }

    /**
     * Android interdit d'ouvrir une fenêtre depuis l'arrière-plan. On attend
     * donc que l'app soit au premier plan pour afficher la confirmation.
     */
    private fun openConfirmations() {
        val installer = (application as TntStoreApp).installer
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                installer.confirmations.collect { intent ->
                    try {
                        startActivity(intent)
                    } catch (_: ActivityNotFoundException) {
                        // Le bouton « Confirmer » reste affiché pour réessayer.
                    }
                }
            }
        }
    }
}
