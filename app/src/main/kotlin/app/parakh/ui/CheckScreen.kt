package app.parakh.ui

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parakh.R
import app.parakh.billing.Plan
import app.parakh.detection.RiskLevel
import app.parakh.detection.Verdict

@Composable
fun CheckScreen(viewModel: CheckViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val billing by viewModel.billingState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // The system photo picker needs no storage permission and only exposes the image the user picks.
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onImage(uri)
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.tagline),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            OutlinedTextField(
                value = state.input,
                onValueChange = viewModel::onInputChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp),
                label = { Text(stringResource(R.string.input_hint)) },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { context.readClipboardText()?.let(viewModel::onInputChange) }) {
                    Text(stringResource(R.string.action_paste))
                }
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = !state.isReadingImage,
                ) {
                    Text(stringResource(R.string.action_screenshot))
                }
                Button(
                    onClick = { viewModel.check() },
                    enabled = state.input.isNotBlank() && !state.isChecking && !state.isReadingImage,
                ) {
                    Text(stringResource(R.string.action_check))
                }
                TextButton(onClick = viewModel::clear, enabled = state.input.isNotEmpty()) {
                    Text(stringResource(R.string.action_clear))
                }
            }

            if (state.isReadingImage) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.reading_image), style = MaterialTheme.typography.bodyMedium)
            }
            when (state.imageNotice) {
                ImageNotice.NO_TEXT_FOUND -> Text(
                    stringResource(R.string.notice_no_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                ImageNotice.COULD_NOT_READ -> Text(
                    stringResource(R.string.notice_unreadable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                null -> Unit
            }

            PlanStatus(
                plan = state.plan,
                freeChecksLeft = state.freeChecksLeft,
                onUpgrade = viewModel::openPaywall,
            )

            state.verdict?.let { verdict ->
                VerdictCard(verdict)
                if (verdict.risk != RiskLevel.LOW) ReportActions()
            }

            Text(
                text = stringResource(R.string.privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (state.showPaywall) {
        PaywallSheet(
            billing = billing,
            becauseLimitReached = state.paywallBecauseLimit,
            onSubscribe = { option -> context.findActivity()?.let { viewModel.subscribe(it, option) } },
            onRestore = viewModel::restorePurchase,
            onDismiss = viewModel::dismissPaywall,
        )
    }
}

@Composable
private fun PlanStatus(plan: Plan, freeChecksLeft: Int?, onUpgrade: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        when {
            plan == Plan.PLUS -> Text(
                stringResource(R.string.plus_active),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            freeChecksLeft != null -> {
                Text(
                    pluralStringResource(R.plurals.free_checks_left, freeChecksLeft, freeChecksLeft),
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = onUpgrade) { Text(stringResource(R.string.action_go_unlimited)) }
            }
        }
    }
}

@Composable
private fun VerdictCard(verdict: Verdict) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (verdict.risk) {
        RiskLevel.HIGH -> colors.errorContainer to colors.onErrorContainer
        RiskLevel.MEDIUM -> colors.tertiaryContainer to colors.onTertiaryContainer
        RiskLevel.LOW -> colors.secondaryContainer to colors.onSecondaryContainer
    }
    val title = when (verdict.risk) {
        RiskLevel.HIGH -> R.string.risk_high_title
        RiskLevel.MEDIUM -> R.string.risk_medium_title
        RiskLevel.LOW -> R.string.risk_low_title
    }
    val body = when (verdict.risk) {
        RiskLevel.HIGH -> R.string.risk_high_body
        RiskLevel.MEDIUM -> R.string.risk_medium_body
        RiskLevel.LOW -> R.string.risk_low_body
    }

    Card(colors = CardDefaults.cardColors(containerColor = container, contentColor = content)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(stringResource(body), style = MaterialTheme.typography.bodyMedium)

            val reasons = verdict.signals.mapNotNull { signalExplanationRes(it.id) }
            if (reasons.isNotEmpty()) {
                Text(
                    stringResource(R.string.reasons_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                reasons.forEach { reason ->
                    Text("•  " + stringResource(reason), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun ReportActions() {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.report_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        OutlinedButton(
            onClick = { context.openUrl(ReportTargets.CHAKSHU_URL) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.report_chakshu)) }
        OutlinedButton(
            onClick = { context.dial(ReportTargets.HELPLINE_NUMBER) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.report_lost_money)) }
        OutlinedButton(
            onClick = { context.openUrl(ReportTargets.CYBERCRIME_URL) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.report_cybercrime)) }
    }
}

/** Reads the clipboard only when the user taps Paste (Android also shows its own "pasted" notice). */
private fun Context.readClipboardText(): String? {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = clipboard.primaryClip?.takeIf { it.itemCount > 0 } ?: return null
    return clip.getItemAt(0).coerceToText(this)?.toString()
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
