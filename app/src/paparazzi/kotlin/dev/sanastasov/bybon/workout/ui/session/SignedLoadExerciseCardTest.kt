package dev.sanastasov.bybon.workout.ui.session

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import dev.sanastasov.bybon.paparazzi.bybonSnapshot
import dev.sanastasov.bybon.workout.domain.BodyPart
import dev.sanastasov.bybon.workout.domain.Equipment
import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.ExerciseSet
import dev.sanastasov.bybon.workout.domain.LoadSign
import dev.sanastasov.bybon.workout.domain.Mechanic
import dev.sanastasov.bybon.workout.domain.PreviousSetPerformance
import dev.sanastasov.bybon.workout.domain.SetState
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.WorkoutExercise
import dev.sanastasov.bybon.workout.ui.ExerciseCard
import dev.sanastasov.bybon.workout.ui.ExerciseCardMode
import org.junit.Rule
import org.junit.Test

class SignedLoadExerciseCardTest {

    @get:Rule
    val paparazzi: Paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_9,
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test
    fun addedWeightAndAssistanceOnOneExercise() {
        val bodyWeight = Weight.kilograms(80)
        paparazzi.bybonSnapshot {
            Surface(Modifier.fillMaxWidth()) {
                Column {
                    ExerciseCard(
                        exercise = signedExercise(
                            id = "assisted-pull-ups",
                            name = "Assisted Pull Ups",
                            bodyPart = BodyPart.Back,
                            equipment = Equipment.AssistedBodyWeight,
                            bodyWeight = bodyWeight,
                            sets = listOf(
                                signedSet(
                                    definition = pullUp,
                                    weight = Weight.kilograms(12.5f),
                                    sign = LoadSign.Assistance,
                                    previousWeight = Weight.kilograms(15),
                                    previousSign = LoadSign.Assistance,
                                    bodyWeight = bodyWeight,
                                ),
                                signedSet(
                                    definition = pullUp,
                                    weight = Weight.kilograms(5),
                                    sign = LoadSign.Added,
                                    previousWeight = null,
                                    previousSign = LoadSign.Added,
                                    bodyWeight = bodyWeight,
                                ),
                            ),
                        ),
                        mode = ExerciseCardMode.Overview,
                        onEvent = {},
                    )
                    ExerciseCard(
                        exercise = signedExercise(
                            id = "chest-dip",
                            name = "Chest Dip",
                            bodyPart = BodyPart.Chest,
                            equipment = Equipment.Bodyweight,
                            bodyWeight = bodyWeight,
                            sets = listOf(
                                signedSet(
                                    definition = dip,
                                    weight = Weight.kilograms(10),
                                    sign = LoadSign.Assistance,
                                    previousWeight = Weight.kilograms(5),
                                    previousSign = LoadSign.Added,
                                    bodyWeight = bodyWeight,
                                ),
                            ),
                        ),
                        mode = ExerciseCardMode.Overview,
                        onEvent = {},
                    )
                }
            }
        }
    }
}

private val pullUp = exerciseDefinition(
    id = "assisted-pull-ups",
    name = "Assisted Pull Ups",
    bodyPart = BodyPart.Back,
    equipment = Equipment.AssistedBodyWeight,
)

private val dip = exerciseDefinition(
    id = "chest-dip",
    name = "Chest Dip",
    bodyPart = BodyPart.Chest,
    equipment = Equipment.Bodyweight,
)

private fun exerciseDefinition(
    id: String,
    name: String,
    bodyPart: BodyPart,
    equipment: Equipment,
): ExerciseDefinition = ExerciseDefinition(
    id = id,
    name = name,
    bodyPart = bodyPart,
    equipment = equipment,
    mechanic = Mechanic.Compound,
)

private fun signedExercise(
    id: String,
    name: String,
    bodyPart: BodyPart,
    equipment: Equipment,
    bodyWeight: Weight,
    sets: List<ExerciseSet>,
): WorkoutExercise = WorkoutExercise(
    exerciseDefinition = exerciseDefinition(id, name, bodyPart, equipment),
    repRange = 6..10,
    sets = sets.map { it.copy(bodyWeight = bodyWeight) },
)

private fun signedSet(
    definition: ExerciseDefinition,
    weight: Weight?,
    sign: LoadSign,
    previousWeight: Weight?,
    previousSign: LoadSign,
    bodyWeight: Weight,
): ExerciseSet = ExerciseSet(
    exerciseDefinition = definition,
    weight = weight,
    reps = 8,
    setState = SetState.NotStated,
    previous = PreviousSetPerformance(
        weight = previousWeight,
        reps = 8,
        bodyWeight = bodyWeight,
        loadSign = previousSign,
    ),
    bodyWeight = bodyWeight,
    loadSign = sign,
)
