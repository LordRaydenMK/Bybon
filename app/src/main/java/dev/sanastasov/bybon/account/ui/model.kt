package dev.sanastasov.bybon.account.ui

import dev.sanastasov.bybon.bodyweight.domain.WeightConflict
import dev.sanastasov.bybon.bodyweight.domain.WeightImportSummary
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncIssue
import java.time.Instant

sealed class AccountUiState {
    data class SignedOut(
        val message: String? = null,
    ) : AccountUiState()

    data object SigningIn : AccountUiState()

    data class SignedIn(
        val email: String,
        val backup: BackupUi,
        val confirmSignOut: Boolean = false,
        val syncIssue: WeightSyncIssue? = null,
        val syncFailed: Boolean = false,
        val summary: WeightImportSummary? = null,
    ) : AccountUiState()
}

/** Pending means local weights are waiting to be written to the backup. */
sealed class BackupUi {
    data object NeverBackedUp : BackupUi()

    data object Pending : BackupUi()

    data class UpToDate(
        val lastBackup: Instant,
        val weightCount: Int,
    ) : BackupUi()

    data class PendingSince(
        val lastBackup: Instant,
    ) : BackupUi()
}

internal const val BACKUP_FAILED_TEXT = "Backup failed"

internal fun WeightSyncIssue.detail(): String = when (this) {
    is WeightSyncIssue.Conflict -> conflict.detail()
}

internal fun WeightConflict.detail(): String = when (this) {
    is WeightConflict.DifferentAccount -> "This phone has weights from another account."
    WeightConflict.OverlappingDates -> "The backup and this phone have different weights."
}

internal fun weightCountLabel(count: Int): String {
    val noun = if (count == 1) "weight" else "weights"
    return "$count $noun"
}

sealed interface AccountAction {
    class OnSignInClicked(
        val idToken: suspend () -> String,
    ) : AccountAction
    data object OnSignOutClicked : AccountAction
    data object OnSignOutConfirmed : AccountAction
    data object OnSignOutDismissed : AccountAction
    data object DismissImportSummary : AccountAction
}
