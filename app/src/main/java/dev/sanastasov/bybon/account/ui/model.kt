package dev.sanastasov.bybon.account.ui

import dev.sanastasov.bybon.account.domain.AccountSignInHost
import dev.sanastasov.bybon.bodyweight.domain.WeightConflict
import dev.sanastasov.bybon.bodyweight.domain.WeightImportSummary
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
        val conflict: WeightConflict? = null,
        val summary: WeightImportSummary? = null,
    ) : AccountUiState()
}

/** Pending means local weights are waiting to be written to the backup. */
sealed class BackupUi {
    data object NeverBackedUp : BackupUi()

    data object Pending : BackupUi()

    data class UpToDate(
        val lastBackup: Instant,
    ) : BackupUi()

    data class PendingSince(
        val lastBackup: Instant,
    ) : BackupUi()
}

fun WeightConflict.detail(): String = when (this) {
    is WeightConflict.DifferentAccount -> "This phone has weights from another account."
    WeightConflict.OverlappingDates -> "The backup and this phone have different weights."
}

sealed interface AccountAction {
    data class OnSignInClicked(
        val host: AccountSignInHost,
    ) : AccountAction
    data object OnSignOutClicked : AccountAction
    data object OnSignOutConfirmed : AccountAction
    data object OnSignOutDismissed : AccountAction
    data object DismissImportSummary : AccountAction
}
