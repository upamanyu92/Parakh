package app.parakh

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.parakh.share.IncomingText
import app.parakh.ui.CheckScreen
import app.parakh.ui.CheckViewModel
import app.parakh.ui.ParakhTheme

class MainActivity : ComponentActivity() {
    private val viewModel: CheckViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only the first launch carries a fresh share; after rotation the ViewModel already holds the result.
        if (savedInstanceState == null) handleIncoming(intent)
        setContent {
            ParakhTheme {
                CheckScreen(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncoming(intent)
    }

    private fun handleIncoming(intent: Intent?) {
        IncomingText.from(intent)?.let(viewModel::onIncomingText)
    }
}
