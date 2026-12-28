package dev.sanastasov.bybon.workout.ui.edit

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import dev.sanastasov.bybon.paparazzi.bybonSnapshot
import org.junit.Rule
import org.junit.Test

class EditWorkoutScreenTest {

    @get:Rule
    val paparazzi: Paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_9,
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test
    fun content() {
        paparazzi.bybonSnapshot {
            EditWorkoutContent(previewEditExercise(), {}, {})
        }
    }
}
