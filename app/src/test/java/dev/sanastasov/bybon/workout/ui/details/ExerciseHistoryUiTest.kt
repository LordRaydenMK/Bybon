package dev.sanastasov.bybon.workout.ui.details

import dev.sanastasov.bybon.domain.toDisplayDate
import dev.sanastasov.bybon.workout.data.completedExercise
import dev.sanastasov.bybon.workout.data.completedSession
import dev.sanastasov.bybon.workout.domain.OneRmChange
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.estimateOneRmKg
import dev.sanastasov.bybon.workout.domain.exercisePerformance
import dev.sanastasov.bybon.workout.domain.exerciseSessionHistory
import dev.sanastasov.bybon.workout.domain.oneRmChange
import java.time.LocalDateTime
import org.junit.Test

class ExerciseHistoryUiTest {

    @Test
    fun `maps every past session with the same set rows as exercise details`() {
        val now = LocalDateTime.of(2026, 10, 22, 18, 0)
        val oldest = benchSession(now.minusDays(20), 40f to 8)
        val recent = (0 until 12).map { index ->
            benchSession(now.minusDays(index.toLong() + 1), 50f to 8)
        }
        val sessions = listOf(oldest) + recent
        val history = sessions.exerciseSessionHistory("bench-press", now).map { it.toSessionUi() }
        val details = sessions.exercisePerformance("bench-press", now)

        assert(history.size == 13)
        assert(details.recentSessions.size == 12)
        assert(history.take(12) == details.recentSessions.map { it.toSessionUi() })
        assert(history.last().dateLabel == oldest.startedAt.toLocalDate().toDisplayDate())
        assert(history.last().sets.single().oneRmChange == null)
        val newest = history.first().sets.single()
        assert(newest.oneRmChange == oneRmChange(oneRm(50f, 8), oneRm(50f, 8)))
        assert(newest.oneRmChange == OneRmChange.Maintained)
        assert(history[11].sets.single().oneRmChange is OneRmChange.Improved)
        assert(EMPTY_EXERCISE_HISTORY_MESSAGE == "No working sets yet.")
    }

    private fun benchSession(startedAt: LocalDateTime, vararg weightAndReps: Pair<Float, Int>) =
        completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = startedAt,
            exercises = listOf(completedExercise("bench-press", *weightAndReps)),
        )

    private fun oneRm(kg: Float, reps: Int): Weight = Weight.kilograms(estimateOneRmKg(kg, reps))
}
