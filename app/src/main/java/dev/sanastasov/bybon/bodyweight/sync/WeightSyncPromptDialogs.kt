package dev.sanastasov.bybon.bodyweight.sync

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import dev.sanastasov.bybon.bodyweight.domain.WeightImportSummary
import dev.sanastasov.bybon.domain.toDisplayDate

@Composable
fun WeightSyncPromptDialogs(prompt: WeightSyncPrompt, onAction: (WeightSyncPromptAction) -> Unit) {
    when (prompt) {
        WeightSyncPrompt.None -> Unit
        is WeightSyncPrompt.Summary -> WeightImportDialog(prompt.summary, onAction)
    }
}

@Composable
private fun WeightImportDialog(
    summary: WeightImportSummary,
    onAction: (WeightSyncPromptAction) -> Unit,
) {
    val noun = if (summary.count == 1) "weight" else "weights"
    AlertDialog(
        onDismissRequest = { onAction(WeightSyncPromptAction.DismissSummary) },
        title = { Text("Weights imported") },
        text = {
            Text(
                "Imported ${summary.count} $noun, from " +
                    "${summary.span.earliest.toDisplayDate()} to ${summary.span.latest.toDisplayDate()}.",
            )
        },
        confirmButton = {
            TextButton({ onAction(WeightSyncPromptAction.DismissSummary) }) { Text("OK") }
        },
    )
}
