package dev.sanastasov.bybon.workout.ui.details

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import dev.sanastasov.bybon.paparazzi.bybonSnapshot
import dev.sanastasov.bybon.workout.domain.OneRmChange
import dev.sanastasov.bybon.workout.domain.Weight
import org.junit.Rule
import org.junit.Test

class ExerciseHistoryScreenTest {

    @get:Rule
    val paparazzi: Paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_9.copy(
            screenHeight = DeviceConfig.PIXEL_9.screenHeight * 2,
        ),
        theme = "android:Theme.Material.Light.NoActionBar",
        useDeviceResolution = true,
    )

    @Test
    fun empty() {
        paparazzi.bybonSnapshot {
            ExerciseHistoryContent(
                ExerciseHistoryUiState.Content(name = "Barbell Bench Press"),
                {},
            )
        }
    }

    @Test
    fun sessions() {
        paparazzi.bybonSnapshot {
            ExerciseHistoryContent(benchPressHistory(), {})
        }
    }
}

private fun benchPressHistory(): ExerciseHistoryUiState.Content =
    ExerciseHistoryUiState.Content(
        name = "Barbell Bench Press",
        sessions = listOf(
            ExerciseDetailsSessionUi(
                dateLabel = "20 Sep 2026",
                planName = "Full Body A",
                sets = listOf(
                    ExerciseDetailsSetUi(
                        1,
                        "60",
                        8,
                        Weight.kilograms(75f),
                        OneRmChange.Improved(OneRmChange.How.OneRm(Weight.kilograms(3f))),
                    ),
                    ExerciseDetailsSetUi(
                        2,
                        "60",
                        7,
                        Weight.kilograms(72f),
                        OneRmChange.Declined(OneRmChange.How.OneRm(Weight.kilograms(1.5f))),
                    ),
                ),
            ),
            ExerciseDetailsSessionUi(
                dateLabel = "2 Aug 2026",
                planName = "Full Body B",
                sets = listOf(
                    ExerciseDetailsSetUi(
                        1,
                        "58",
                        8,
                        Weight.kilograms(74f),
                        OneRmChange.Improved(OneRmChange.How.OneRm(Weight.kilograms(4f))),
                    ),
                    ExerciseDetailsSetUi(
                        2,
                        "58",
                        7,
                        Weight.kilograms(72f),
                        OneRmChange.Improved(OneRmChange.How.OneRm(Weight.kilograms(4f))),
                    ),
                ),
            ),
            ExerciseDetailsSessionUi(
                dateLabel = "12 Jul 2026",
                planName = "Full Body A",
                sets = listOf(
                    ExerciseDetailsSetUi(1, "55", 8, Weight.kilograms(70f)),
                    ExerciseDetailsSetUi(2, "55", 7, Weight.kilograms(68f)),
                ),
            ),
            ExerciseDetailsSessionUi(
                dateLabel = "1 Jun 2026",
                planName = "Full Body B",
                sets = listOf(
                    ExerciseDetailsSetUi(1, "50", 8, Weight.kilograms(62.5f)),
                    ExerciseDetailsSetUi(2, "50", 7, Weight.kilograms(60f)),
                ),
            ),
        ),
    )
