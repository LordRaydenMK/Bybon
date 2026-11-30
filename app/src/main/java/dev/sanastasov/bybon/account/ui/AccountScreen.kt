package dev.sanastasov.bybon.account.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marcellogalhardo.retained.compose.retain
import dev.sanastasov.bybon.bodyweight.domain.WeightImportSummary
import dev.sanastasov.bybon.bodyweight.domain.detail
import dev.sanastasov.bybon.domain.toDisplayDate
import dev.sanastasov.bybon.main.MainModule
import dev.sanastasov.bybon.ui.components.BybonTopAppBar
import dev.sanastasov.bybon.ui.defaultScope
import dev.sanastasov.bybon.ui.theme.BybonTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*

@Composable
fun MainModule.AccountScreen(onNavigateBack: () -> Unit) {
    val viewModel = retain {
        AccountViewModel(
            accountAuth,
            accountSignIn,
            bodyWeightRepository,
            weightSyncScheduler,
            weightSyncNotifier,
            it.defaultScope(),
        )
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState) {
        if (uiState is AccountUiState.SignedIn) viewModel.onAccountShown()
    }
    AccountScreenContent(
        uiState,
        viewModel::onAction,
        onNavigateBack,
        accountSignIn.buttonLabel,
    )
}

@Composable
fun AccountScreenContent(
    uiState: AccountUiState,
    onAction: (AccountAction) -> Unit,
    onNavigateBack: () -> Unit,
    signInLabel: String = "Sign in with Google",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val idToken: suspend () -> String = { credentialManager.googleIdToken(context) }
    Scaffold(
        modifier.fillMaxSize(),
        topBar = { BybonTopAppBar("Account", onNavigateBack) },
    ) { contentPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (uiState) {
                is AccountUiState.SignedIn -> SignedInContent(uiState, onAction)

                is AccountUiState.SignedOut -> SignedOutContent(
                    uiState.message,
                    false,
                    signInLabel,
                    onAction,
                    idToken,
                )

                AccountUiState.SigningIn -> SignedOutContent(
                    null,
                    true,
                    signInLabel,
                    onAction,
                    idToken,
                )
            }
        }
    }
    if (uiState is AccountUiState.SignedIn) {
        if (uiState.confirmSignOut) {
            AlertDialog(
                onDismissRequest = { onAction(AccountAction.OnSignOutDismissed) },
                title = { Text("Sign out?") },
                confirmButton = {
                    TextButton({ onAction(AccountAction.OnSignOutConfirmed) }) { Text("Sign out") }
                },
                dismissButton = {
                    TextButton({ onAction(AccountAction.OnSignOutDismissed) }) { Text("Cancel") }
                },
            )
        }
        uiState.summary?.let { summary -> WeightImportDialog(summary, onAction) }
    }
}

@Composable
private fun SignedInContent(uiState: AccountUiState.SignedIn, onAction: (AccountAction) -> Unit) {
    BackupStatus(uiState.backup)
    uiState.syncIssue?.let { issue ->
        Text(issue.detail(), style = MaterialTheme.typography.bodyMedium)
    }
    Text(uiState.email, style = MaterialTheme.typography.bodyLarge)
    OutlinedButton({ onAction(AccountAction.OnSignOutClicked) }, Modifier.fillMaxWidth()) {
        Text("Sign out")
    }
}

@Composable
private fun SignedOutContent(
    message: String?,
    signingIn: Boolean,
    signInLabel: String,
    onAction: (AccountAction) -> Unit,
    idToken: suspend () -> String,
) {
    Button(
        { onAction(AccountAction.OnSignInClicked(idToken)) },
        Modifier.fillMaxWidth(),
        enabled = !signingIn,
    ) {
        Text(signInLabel)
    }
    message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun BackupStatus(backup: BackupUi) {
    when (backup) {
        BackupUi.NeverBackedUp -> Unit

        BackupUi.Pending -> PendingBackupText()

        is BackupUi.UpToDate -> LastBackupText(backup.lastBackup, backup.syncedEntries)

        is BackupUi.PendingSince -> {
            PendingBackupText()
            LastBackupText(backup.lastBackup, backup.syncedEntries)
        }
    }
}

@Composable
private fun PendingBackupText() {
    Text("Backup pending", style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun LastBackupText(lastBackup: Instant, syncedEntries: Int?) {
    Text(
        "Last backup ${formatLastBackup(lastBackup)}",
        style = MaterialTheme.typography.bodyMedium,
    )
    syncedEntries?.let { count ->
        Text(syncedEntriesLabel(count), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun WeightImportDialog(summary: WeightImportSummary, onAction: (AccountAction) -> Unit) {
    val noun = if (summary.count == 1) "weight" else "weights"
    AlertDialog(
        onDismissRequest = { onAction(AccountAction.DismissImportSummary) },
        title = { Text("Weights imported") },
        text = {
            Text(
                "Imported ${summary.count} $noun, from " +
                    "${summary.span.earliest.toDisplayDate()} to ${summary.span.latest.toDisplayDate()}.",
            )
        },
        confirmButton = {
            TextButton({ onAction(AccountAction.DismissImportSummary) }) { Text("OK") }
        },
    )
}

private fun formatLastBackup(instant: Instant): String {
    val formatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.US)
        .withZone(ZoneId.systemDefault())
    return formatter.format(instant)
}

@Preview
@Composable
private fun AccountScreenSignedOutPreview() {
    BybonTheme {
        AccountScreenContent(
            AccountUiState.SignedOut(),
            {},
            {},
        )
    }
}

@Preview
@Composable
private fun AccountScreenSignedInPreview() {
    BybonTheme {
        AccountScreenContent(
            AccountUiState.SignedIn("stolea@gmail.com", BackupUi.NeverBackedUp),
            {},
            {},
        )
    }
}
