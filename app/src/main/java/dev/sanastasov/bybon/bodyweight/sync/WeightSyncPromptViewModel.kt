package dev.sanastasov.bybon.bodyweight.sync

import dev.sanastasov.bybon.account.domain.AccountAuth
import dev.sanastasov.bybon.bodyweight.domain.BodyWeightRepository
import dev.sanastasov.bybon.bodyweight.domain.WeightImportSummary
import dev.sanastasov.bybon.ui.stateInWhileInForeground
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class WeightSyncPromptViewModel(
    private val repository: BodyWeightRepository,
    private val accountAuth: AccountAuth,
    private val coroutineScope: CoroutineScope,
) {

    val prompt: StateFlow<WeightSyncPrompt> = combine(
        accountAuth.user(),
        repository.backupStatus(),
    ) { user, status ->
        when {
            user == null || status.summary == null -> WeightSyncPrompt.None
            else -> WeightSyncPrompt.Summary(status.summary)
        }
    }.stateInWhileInForeground(coroutineScope, WeightSyncPrompt.None)

    fun onAction(action: WeightSyncPromptAction) {
        when (action) {
            WeightSyncPromptAction.DismissSummary -> dismissSummary()
        }
    }

    private fun dismissSummary() {
        coroutineScope.launch { repository.dismissSummary() }
    }
}

sealed interface WeightSyncPrompt {
    data object None : WeightSyncPrompt

    data class Summary(
        val summary: WeightImportSummary,
    ) : WeightSyncPrompt
}

sealed interface WeightSyncPromptAction {
    data object DismissSummary : WeightSyncPromptAction
}
