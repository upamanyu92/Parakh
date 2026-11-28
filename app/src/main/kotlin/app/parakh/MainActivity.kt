package app.parakh

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.parakh.share.IncomingContent
import app.parakh.ui.CheckScreen
import app.parakh.ui.CheckViewModel
import app.parakh.ui.ParakhTheme

class MainActivity : ComponentActivity() {
    private val viewModel: CheckViewModel by viewModels { CheckViewModel.Factory }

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

    override fun onResume() {
        super.onResume()
        // Pick up purchases made elsewhere (another device, Play Store) and refresh prices.
        (application as ParakhApp).container.billing.refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncoming(intent)
    }

    private fun handleIncoming(intent: Intent?) {
        when (val content = IncomingContent.from(intent)) {
            is IncomingContent.Text -> viewModel.onIncomingText(content.text)
            is IncomingContent.Image -> viewModel.onImage(content.uri)
            null -> Unit
        }
    }
}
