package app.parakh.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.parakh.detection.DetectionEngine
import app.parakh.detection.InputSource
import app.parakh.detection.ScanInput
import app.parakh.detection.Verdict
import app.parakh.share.IncomingText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CheckUiState(
    val input: String = "",
    val verdict: Verdict? = null,
    val isChecking: Boolean = false,
)

/**
 * Privacy by construction: the message lives only in this ViewModel's memory.
 * Nothing is written to disk, logged, or sent over the network.
 */
class CheckViewModel(
    private val engine: DetectionEngine = DetectionEngine(),
) : ViewModel() {

    private val _state = MutableStateFlow(CheckUiState())
    val state: StateFlow<CheckUiState> = _state.asStateFlow()

    fun onInputChange(text: String) {
        _state.update { it.copy(input = text.take(IncomingText.MAX_CHARS), verdict = null) }
    }

    /** A message shared into the app: show it and check it straight away. */
    fun onIncomingText(text: String) {
        onInputChange(text)
        check(InputSource.SHARE)
    }

    fun check(source: InputSource = InputSource.PASTE) {
        val text = _state.value.input
        if (text.isBlank()) return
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
        _state.value = CheckUiState()
    }
}
