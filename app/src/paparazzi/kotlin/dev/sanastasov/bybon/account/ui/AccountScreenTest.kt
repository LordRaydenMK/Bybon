package dev.sanastasov.bybon.account.ui

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import dev.sanastasov.bybon.bodyweight.domain.WeightConflict
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncIssue
import dev.sanastasov.bybon.paparazzi.bybonSnapshot
import java.time.Instant
import java.util.*
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AccountScreenTest {

    @get:Rule
    val paparazzi: Paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_9,
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    private val defaultTimeZone: TimeZone = TimeZone.getDefault()

    /** The last backup time is formatted in the default zone. */
    @Before
    fun useUtc() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun restoreTimeZone() {
        TimeZone.setDefault(defaultTimeZone)
    }

    @Test
    fun signedOut() {
        paparazzi.bybonSnapshot {
            AccountScreenContent(
                AccountUiState.SignedOut(),
                {},
                {},
            )
        }
    }

    @Test
    fun signedIn() {
        paparazzi.bybonSnapshot {
            AccountScreenContent(
                AccountUiState.SignedIn("john.doe@example.com", BackupUi.NeverBackedUp),
                {},
                {},
            )
        }
    }

    @Test
    fun confirmSignOut() {
        paparazzi.bybonSnapshot {
            AccountScreenContent(
                AccountUiState.SignedIn(
                    email = "john.doe@example.com",
                    backup = BackupUi.NeverBackedUp,
                    confirmSignOut = true,
                ),
                {},
                {},
            )
        }
    }

    @Test
    fun pendingBackupWithConflict() {
        paparazzi.bybonSnapshot {
            AccountScreenContent(
                AccountUiState.SignedIn(
                    email = "john.doe@example.com",
                    backup = BackupUi.PendingSince(Instant.parse("2026-02-01T09:30:00Z")),
                    syncIssue = WeightSyncIssue.Conflict(WeightConflict.OverlappingDates),
                ),
                {},
                {},
            )
        }
    }

    @Test
    fun backedUpWeights() {
        paparazzi.bybonSnapshot {
            AccountScreenContent(
                AccountUiState.SignedIn(
                    email = "john.doe@example.com",
                    backup = BackupUi.UpToDate(
                        lastBackup = Instant.parse("2026-02-01T09:30:00Z"),
                        weightCount = 4,
                    ),
                ),
                {},
                {},
            )
        }
    }

    @Test
    fun backupFailed() {
        paparazzi.bybonSnapshot {
            AccountScreenContent(
                AccountUiState.SignedIn(
                    email = "john.doe@example.com",
                    backup = BackupUi.Pending,
                    syncIssue = WeightSyncIssue.Failed,
                ),
                {},
                {},
            )
        }
    }
}
