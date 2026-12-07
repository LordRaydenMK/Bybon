package dev.sanastasov.bybon.workout.domain

import java.time.LocalDateTime
import kotlin.time.Duration.Companion.minutes
import org.junit.Test

class TimesPerformedTest {

    @Test
    fun `counts each completed exercise once per session`() {
        val sessions = listOf(
            session(
                LocalDateTime.of(2026, 1, 1, 9, 0),
                exercise("bench", completed = true),
                exercise("bench", completed = true),
            ),
            session(
                LocalDateTime.of(2026, 1, 3, 9, 0),
                exercise("bench", completed = true),
                exercise("curl", completed = true),
            ),
        )

        assert(
            sessions.timesPerformedByExercise() == mapOf(
                "bench" to 2,
                "curl" to 1,
            ),
        )
    }

    @Test
    fun `counts a finished exercise in an open session and ignores unfinished ones`() {
        val sessions = listOf(
            session(
                LocalDateTime.of(2026, 1, 2, 9, 0),
                exercise("bench", completed = true),
                exercise("curl", completed = false),
            ),
            session(
                LocalDateTime.of(2026, 1, 4, 9, 0),
                exercise("squat", completed = false),
            ),
        )

        assert(sessions.timesPerformedByExercise() == mapOf("bench" to 1))
    }

    @Test
    fun `orders exercises performed more often first and keeps catalog order on ties`() {
        val curl = definition("curl")
        val press = definition("press")
        val row = definition("row")
        val ordered = listOf(curl, press, row).orderedByTimesPerformed(
            mapOf("press" to 4, "curl" to 1, "row" to 1),
        )

        assert(ordered.map { it.id } == listOf("press", "curl", "row"))
    }

    private fun session(
        startedAt: LocalDateTime,
        vararg exercises: WorkoutExercise,
    ): WorkoutSession = WorkoutSession(
        planId = WorkoutPlanId("plan"),
        planName = "Plan",
        note = null,
        exercises = exercises.toList(),
        startedAt = startedAt,
        duration = 40.minutes,
    )

    private fun exercise(id: String, completed: Boolean): WorkoutExercise {
        val definition = definition(id)
        return WorkoutExercise(
            exerciseDefinition = definition,
            repRange = 8..10,
            sets = listOf(
                ExerciseSet(
                    exerciseDefinition = definition,
                    weight = Weight.kilograms(20f),
                    reps = 8,
                    setState = if (completed) SetState.Completed() else SetState.NotStated,
                ),
            ),
        )
    }

    private fun definition(id: String): ExerciseDefinition = ExerciseDefinition(
        id = id,
        name = id,
        bodyPart = BodyPart.Chest,
        equipment = Equipment.Barbell,
        mechanic = Mechanic.Compound,
    )
}
