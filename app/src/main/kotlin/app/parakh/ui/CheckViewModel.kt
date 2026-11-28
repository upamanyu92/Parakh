package app.parakh.ui

import android.app.Activity
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.parakh.ParakhApp
import app.parakh.billing.BillingRepository
import app.parakh.billing.CheckGate
import app.parakh.billing.PaywallOption
import app.parakh.billing.Plan
import app.parakh.detection.DetectionEngine
import app.parakh.detection.InputSource
import app.parakh.detection.ScanInput
import app.parakh.detection.Verdict
import app.parakh.ocr.ScreenshotTextExtractor
import app.parakh.ocr.TextResult
import app.parakh.share.IncomingText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Messages shown under the buttons when reading an image did not produce text. */
enum class ImageNotice { NO_TEXT_FOUND, COULD_NOT_READ }

data class CheckUiState(
    val input: String = "",
    val verdict: Verdict? = null,
    val isChecking: Boolean = false,
    val isReadingImage: Boolean = false,
    val imageNotice: ImageNotice? = null,
    val plan: Plan = Plan.FREE,
    /** Free checks left today, or null when the plan is unlimited. */
    val freeChecksLeft: Int? = null,
    val showPaywall: Boolean = false,
    /** True when the paywall opened because the daily limit was hit (not because the user tapped Upgrade). */
    val paywallBecauseLimit: Boolean = false,
)

/**
 * Privacy by construction: message text and images live only in memory here. Nothing is written
 * to disk, logged, or sent over the network. Only a per-day check counter is persisted.
 */
class CheckViewModel(
    private val engine: DetectionEngine,
    private val gate: CheckGate,
    private val billing: BillingRepository,
    private val extractor: ScreenshotTextExtractor,
) : ViewModel() {

    private val _state = MutableStateFlow(CheckUiState())
    val state: StateFlow<CheckUiState> = _state.asStateFlow()

    val billingState: StateFlow<BillingRepository.State> = billing.state

    init {
        viewModelScope.launch {
            billing.state.collect { b ->
                _state.update {
                    it.copy(
                        plan = b.plan,
                        freeChecksLeft = gate.remaining(b.plan),
                        // A successful purchase closes the paywall by itself.
                        showPaywall = it.showPaywall && b.plan == Plan.FREE,
                    )
                }
            }
        }
    }

    fun onInputChange(text: String) {
        _state.update { it.copy(input = text.take(IncomingText.MAX_CHARS), verdict = null, imageNotice = null) }
    }

    /** A message shared into the app: show it and check it straight away. */
    fun onIncomingText(text: String) {
        onInputChange(text)
        check(InputSource.SHARE)
    }

    /** A screenshot or photo: read its text on-device, show that text, then check it. */
    fun onImage(uri: Uri) {
        _state.update { it.copy(isReadingImage = true, imageNotice = null, verdict = null) }
        viewModelScope.launch {
            when (val result = extractor.extract(uri)) {
                is TextResult.Found -> {
                    _state.update { it.copy(isReadingImage = false) }
                    // The text goes into the box so the user can see exactly what was read and fix OCR mistakes.
                    onInputChange(result.text)
                    check(InputSource.SCREENSHOT)
                }
                TextResult.NoText -> _state.update { it.copy(isReadingImage = false, imageNotice = ImageNotice.NO_TEXT_FOUND) }
                TextResult.Unreadable -> _state.update { it.copy(isReadingImage = false, imageNotice = ImageNotice.COULD_NOT_READ) }
            }
        }
    }

    fun check(source: InputSource = InputSource.PASTE) {
        val text = _state.value.input
        if (text.isBlank()) return

        // Reading an image is free; only the check itself counts against the daily limit.
        when (val decision = gate.tryConsume(_state.value.plan)) {
            CheckGate.Result.LimitReached -> {
                _state.update { it.copy(showPaywall = true, paywallBecauseLimit = true, freeChecksLeft = 0) }
                return
            }
            is CheckGate.Result.Allowed -> _state.update { it.copy(freeChecksLeft = decision.remaining) }
        }

        _state.update { it.copy(isChecking = true) }
        viewModelScope.launch {
            val verdict = withContext(Dispatchers.Default) { engine.scan(ScanInput(text = text, source = source)) }
            // Drop the result if the user edited the text while we were scanning.
            _state.update { current ->
                if (current.input == text) current.copy(verdict = verdict, isChecking = false) else current.copy(isChecking = false)
            }
        }
    }

    fun clear() {
        _state.update { CheckUiState(plan = it.plan, freeChecksLeft = it.freeChecksLeft) }
    }

    fun openPaywall() = _state.update { it.copy(showPaywall = true, paywallBecauseLimit = false) }

    fun dismissPaywall() {
        billing.dismissNotice()
        _state.update { it.copy(showPaywall = false) }
    }

    fun subscribe(activity: Activity, option: PaywallOption) {
        billing.launchPurchase(activity, option)
    }

    fun restorePurchase() = billing.restore()

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as ParakhApp).container
                CheckViewModel(DetectionEngine(), container.checkGate, container.billing, container.textExtractor)
            }
        }
    }
}
