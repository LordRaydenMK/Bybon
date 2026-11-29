package dev.sanastasov.bybon.bodyweight.sync

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import dev.sanastasov.bybon.bodyweight.domain.WeightDateSpan
import dev.sanastasov.bybon.bodyweight.domain.WeightImportSummary
import dev.sanastasov.bybon.paparazzi.bybonSnapshot
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test

class WeightSyncPromptDialogsTest {

    @get:Rule
    val paparazzi: Paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_9,
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test
    fun importSummary() {
        paparazzi.bybonSnapshot {
            Box(Modifier.fillMaxSize()) {
                WeightSyncPromptDialogs(
                    WeightSyncPrompt.Summary(
                        WeightImportSummary(
                            count = 2,
                            span = WeightDateSpan(
                                LocalDate.of(2026, 1, 1),
                                LocalDate.of(2026, 2, 1),
                            ),
                        ),
                    ),
                    {},
                )
            }
        }
    }
}
