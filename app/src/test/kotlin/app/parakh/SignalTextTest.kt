package app.parakh

import app.parakh.detection.SignalId
import app.parakh.ui.signalExplanationRes
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SignalTextTest {
    @Test
    fun everyDeclaredSignalHasAnExplanationString() {
        val missing = SignalId.all.filter { signalExplanationRes(it) == null }
        assert(missing.isEmpty()) { "Signal ids without a string resource: $missing" }
    }

    @Test
    fun knownIdMapsToAString() {
        assertNotNull(signalExplanationRes(SignalId.URGENCY))
    }

    @Test
    fun unknownIdMapsToNull() {
        assertNull(signalExplanationRes("does_not_exist"))
    }
}
