package app.parakh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.parakh.R
import app.parakh.billing.BillingRepository
import app.parakh.billing.PaywallOption
import app.parakh.billing.PeriodKind

/**
 * The upgrade sheet. It only promises what exists today (no daily limit) and shows prices exactly as
 * Google Play reports them, in the user's currency (INR in India, with UPI AutoPay handled by Play).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallSheet(
    billing: BillingRepository.State,
    becauseLimitReached: Boolean,
    onSubscribe: (PaywallOption) -> Unit,
    onRestore: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.paywall_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(if (becauseLimitReached) R.string.paywall_limit_reached else R.string.paywall_body),
                style = MaterialTheme.typography.bodyLarge,
            )

            when {
                // Play unreachable, or reachable but the product is not available (sideloaded or unconfigured build).
                billing.status == BillingRepository.Status.UNAVAILABLE ||
                    (billing.status == BillingRepository.Status.READY && billing.options.isEmpty()) ->
                    Text(stringResource(R.string.billing_unavailable), style = MaterialTheme.typography.bodyMedium)
                billing.options.isEmpty() ->
                    Text(stringResource(R.string.billing_loading), style = MaterialTheme.typography.bodyMedium)
                else -> billing.options.forEach { option ->
                    Button(onClick = { onSubscribe(option) }, modifier = Modifier.fillMaxWidth()) {
                        Text(optionLabel(option))
                    }
                }
            }

            when (billing.notice) {
                BillingRepository.Notice.PURCHASE_PENDING ->
                    Text(stringResource(R.string.billing_pending), style = MaterialTheme.typography.bodyMedium)
                BillingRepository.Notice.PURCHASE_FAILED ->
                    Text(
                        stringResource(R.string.billing_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                null -> Unit
            }

            TextButton(onClick = onRestore, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_restore))
            }
            Text(
                text = stringResource(R.string.billing_terms),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_not_now))
            }
        }
    }
}

@Composable
private fun optionLabel(option: PaywallOption): String = when (option.period) {
    PeriodKind.WEEK -> stringResource(R.string.price_per_week, option.formattedPrice)
    PeriodKind.MONTH -> stringResource(R.string.price_per_month, option.formattedPrice)
    PeriodKind.YEAR -> stringResource(R.string.price_per_year, option.formattedPrice)
}
