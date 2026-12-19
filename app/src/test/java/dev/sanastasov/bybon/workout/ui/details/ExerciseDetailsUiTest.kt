package dev.sanastasov.bybon.workout.ui.details

import dev.sanastasov.bybon.domain.toDisplayDate
import dev.sanastasov.bybon.workout.data.completedAssistedExercise
import dev.sanastasov.bybon.workout.data.completedExercise
import dev.sanastasov.bybon.workout.data.completedSession
import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.ExerciseHistoryWindow
import dev.sanastasov.bybon.workout.domain.ExerciseImages
import dev.sanastasov.bybon.workout.domain.ExerciseSessionLog
import dev.sanastasov.bybon.workout.domain.ExerciseSet
import dev.sanastasov.bybon.workout.domain.OneRmChange
import dev.sanastasov.bybon.workout.domain.SetState
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.catalogExercise
import dev.sanastasov.bybon.workout.domain.estimateOneRmKg
import dev.sanastasov.bybon.workout.domain.exercisePerformance
import dev.sanastasov.bybon.workout.domain.oneRmChange
import dev.sanastasov.bybon.workout.domain.toLoggedLoad
import dev.sanastasov.bybon.workout.ui.toLabel
import java.time.LocalDateTime
import org.junit.Test

class ExerciseDetailsUiTest {

    @Test
    fun `maps a full catalog exercise`() {
        val bench = catalogExercise("bench-press").toDetailsUi()

        assert(bench.name == "Barbell Bench Press")
        assert(bench.images is ExerciseImages.StartAndPeak)
        assert(
            bench.facts == listOf(
                "Chest",
                "Barbell",
                "Compound",
                "Push",
                "Intermediate",
            ),
        )
        assert(bench.primaryMuscles == listOf("Pectoralis Major"))
        assert(bench.secondaryMuscles == listOf("Anterior Deltoid", "Triceps Brachii"))
        assert(
            bench.description ==
                "A compound pushing movement that targets the chest, shoulders, and triceps.",
        )
        assert(bench.instructions.size == 5)
        assert(bench.tips.size == 3)
        assert(bench.tags.contains("No Axial Load"))
        assert(bench.tags.contains("Push Day"))
    }

    @Test
    fun `maps a bybon exercise without instructions images or tips`() {
        val row = catalogExercise("iso-lat-row").toDetailsUi()

        assert(row.name == "Iso-Lateral Row (machine)")
        assert(row.images == null)
        assert(row.facts == listOf("Back", "Machine", "Compound", "Pull", "Intermediate"))
        assert(row.primaryMuscles == listOf("Latissimus Dorsi", "Rhomboids"))
        assert(row.secondaryMuscles == listOf("Biceps Brachii", "Posterior Deltoid"))
        assert(row.description == "A pin-loaded row that loads the lats and upper back.")
        assert(row.instructions.isEmpty())
        assert(row.tips.isEmpty())
        assert(row.tags.contains("Knee Safe"))
    }

    @Test
    fun `hides missing catalog fields on a sparse import`() {
        val sparse = ExerciseDefinition(
            id = "custom-curl",
            name = "Custom Curl",
        ).toDetailsUi()

        assert(sparse.name == "Custom Curl")
        assert(sparse.images == null)
        assert(sparse.facts.isEmpty())
        assert(sparse.primaryMuscles.isEmpty())
        assert(sparse.secondaryMuscles.isEmpty())
        assert(sparse.description == null)
        assert(sparse.instructions.isEmpty())
        assert(sparse.tips.isEmpty())
        assert(sparse.tags.isEmpty())
    }

    @Test
    fun `assisted equipment uses the short label`() {
        val pullUp = catalogExercise("assisted-pull-ups").toDetailsUi()

        assert(pullUp.facts.contains("Assisted"))
        assert(!pullUp.facts.contains("AssistedBodyWeight"))
    }

    @Test
    fun `maps a single main image`() {
        val plank = catalogExercise("high-plank").toDetailsUi()

        assert(plank.images is ExerciseImages.Main)
        assert(plank.facts.contains("Static"))
    }

    @Test
    fun `maps PR as estimated 1RM with load and a relative date`() {
        val ui = benchDetailsUi()
        val newerOneRm = Weight.kilograms(estimateOneRmKg(80f, 8))
        val personalRecord = PersonalRecordUi(
            newerOneRm,
            "1 Oct 2026 · 21 days ago",
            "80",
            8,
        )
        assert(ui.historyWindow == ExerciseHistoryWindow.LastTwelveSessions)
        assert(ui.personalRecord == personalRecord)
        assert(
            personalRecordOneRmLabel(personalRecord) == "${newerOneRm.kilograms} kg · 80 kg x 8",
        )
    }

    @Test
    fun `maps chart points with top-set and work-set average 1RM`() {
        val ui = benchDetailsUi()
        val olderTopOneRm = Weight.kilograms(estimateOneRmKg(45f, 12))
        val olderAverageOneRm = averageOneRm(
            estimateOneRmKg(50f, 5),
            estimateOneRmKg(45f, 12),
        )
        val newerOneRm = Weight.kilograms(estimateOneRmKg(80f, 8))
        assert(
            ui.oneRmTrend == listOf(
                ExerciseOneRmPointUi(
                    "10 Aug",
                    olderTopOneRm.kilogramsValue,
                    olderTopOneRm,
                    "45",
                    12,
                    olderAverageOneRm,
                ),
                ExerciseOneRmPointUi(
                    "1 Oct",
                    newerOneRm.kilogramsValue,
                    newerOneRm,
                    "80",
                    8,
                    newerOneRm,
                ),
            ),
        )
        assert(
            oneRmTrendPopupText(ui.oneRmTrend, 0) ==
                "10 Aug  45 kg x 12 · ${olderTopOneRm.kilograms} kg" +
                " · avg ${olderAverageOneRm.kilograms} kg",
        )
        assert(
            oneRmTrendPopupText(ui.oneRmTrend, 1) ==
                "1 Oct  80 kg x 8 · ${newerOneRm.kilograms} kg",
        )
    }

    @Test
    fun `maps working-set history without warmup sets`() {
        val ui = benchDetailsUi()
        val newerOneRm = Weight.kilograms(estimateOneRmKg(80f, 8))
        val previousOneRm = Weight.kilograms(estimateOneRmKg(50f, 5))
        val change = oneRmChange(newerOneRm, previousOneRm)
        assert(ui.recentSessions.map { it.planName } == listOf("Full Body B", "Full Body A"))
        assert(ui.recentSessions.first().dateLabel == "1 Oct 2026")
        assert(
            ui.recentSessions.first().sets == listOf(
                ExerciseDetailsSetUi(1, "80", 8, newerOneRm, change),
            ),
        )
        assert(ui.recentSessions.last().sets.size == 2)
        assert(ui.recentSessions.last().sets.map { it.oneRmChange } == listOf(null, null))
        val firstSet = ui.recentSessions.first().sets.single()
        val changeLabel = checkNotNull(change).toLabel()
        assert(change is OneRmChange.Improved)
        assert(historySetLoadLabel(firstSet) == "1. 80 kg x 8")
        assert(historySetOneRmLabel(firstSet) == "${newerOneRm.kilograms} kg 1RM")
        assert(historySetChangeLabel(firstSet) == changeLabel)
        assert(
            historySetContentDescription(firstSet) ==
                "1. 80 kg x 8, ${newerOneRm.kilograms} kg 1RM, $changeLabel",
        )
        assert(historySetChangeLabel(ui.recentSessions.last().sets.first()) == "-")
    }

    @Test
    fun `compares each work set with the same set from the previous session`() {
        val now = LocalDateTime.of(2026, 10, 22, 18, 0)
        val oldest = benchSession(now.minusDays(21), 40f to 8)
        val middle = benchSession(now.minusDays(14), 50f to 8, 50f to 6)
        val newest = benchSession(now.minusDays(7), 50f to 8, 45f to 8, 55f to 5)
        val ui = catalogExercise("bench-press").toDetailsUi(
            listOf(oldest, middle, newest).exercisePerformance("bench-press", now),
            now,
        )

        val newestSets = ui.recentSessions[0].sets
        val middleSets = ui.recentSessions[1].sets
        assert(
            newestSets.map { it.oneRmChange } == listOf(
                oneRmChange(oneRm(50f, 8), oneRm(50f, 8)),
                oneRmChange(oneRm(45f, 8), oneRm(50f, 6)),
                null,
            ),
        )
        assert(newestSets[0].oneRmChange == OneRmChange.Maintained)
        assert(newestSets[1].oneRmChange is OneRmChange.Declined)
        assert(historySetChangeLabel(newestSets[2]) == "-")
        assert(
            middleSets.map { it.oneRmChange } == listOf(
                oneRmChange(oneRm(50f, 8), oneRm(40f, 8)),
                null,
            ),
        )
        assert(middleSets[0].oneRmChange is OneRmChange.Improved)
        assert(ui.recentSessions[2].sets.single().oneRmChange == null)
    }

    @Test
    fun `oldest visible session still compares with the session before the window`() {
        val now = LocalDateTime.of(2026, 10, 22, 18, 0)
        val beforeWindow = benchSession(now.minusMonths(4), 40f to 8)
        val oldestVisible = benchSession(now.minusMonths(2), 50f to 8)
        val recent = (1..3).map { index ->
            benchSession(now.minusDays(index.toLong()), 60f to 8)
        }
        val ui = catalogExercise("bench-press").toDetailsUi(
            (listOf(beforeWindow, oldestVisible) + recent).exercisePerformance("bench-press", now),
            now,
        )

        assert(ui.historyWindow == ExerciseHistoryWindow.LastThreeMonths)
        assert(ui.recentSessions.size == 4)
        assert(
            ui.recentSessions.last().dateLabel ==
                oldestVisible.startedAt.toLocalDate().toDisplayDate(),
        )
        assert(
            ui.recentSessions.none {
                it.dateLabel == beforeWindow.startedAt.toLocalDate().toDisplayDate()
            },
        )
        val oldest = ui.recentSessions.last().sets.single()
        assert(oldest.oneRmChange == oneRmChange(oneRm(50f, 8), oneRm(40f, 8)))
        assert(oldest.oneRmChange is OneRmChange.Improved)
        assert(historySetChangeLabel(oldest) == checkNotNull(oldest.oneRmChange).toLabel())
    }

    @Test
    fun `assisted work sets use the history performance comparison`() {
        val now = LocalDateTime.of(2026, 10, 22, 18, 0)
        val previous = assistedSession(now.minusDays(7), null, 25f to 8, 20f to 8)
        val current = assistedSession(now.minusDays(1), null, 20f to 8, 25f to 6)
        val ui = catalogExercise("assisted-pull-ups").toDetailsUi(
            listOf(previous, current).exercisePerformance("assisted-pull-ups", now),
            now,
        )

        val sets = ui.recentSessions.first().sets
        assert(
            sets[0].oneRmChange == OneRmChange.Improved(
                OneRmChange.How.Assistance(Weight.kilograms(5)),
            ),
        )
        assert(historySetChangeLabel(sets[0]) == "↑ 5 less")
        assert(
            sets[1].oneRmChange == OneRmChange.Declined(
                OneRmChange.How.Assistance(Weight.kilograms(5)),
            ),
        )
        assert(historySetChangeLabel(sets[1]) == "↓ 5 more")
        assert(
            historySetContentDescription(sets[0]) == "1. -20 kg x 8, -, ↑ 5 less",
        )
    }

    @Test
    fun `assisted work sets keep the 1RM delta when body weight is logged`() {
        val now = LocalDateTime.of(2026, 10, 22, 18, 0)
        val previous = assistedSession(now.minusDays(7), 80f, 25f to 8)
        val current = assistedSession(now.minusDays(1), 80f, 20f to 8)
        val ui = catalogExercise("assisted-pull-ups").toDetailsUi(
            listOf(previous, current).exercisePerformance("assisted-pull-ups", now),
            now,
        )

        val set = ui.recentSessions.first().sets.single()
        assert(set.oneRmChange == oneRmChange(oneRm(60f, 8), oneRm(55f, 8)))
        assert(set.oneRmChange is OneRmChange.Improved)
        assert(historySetChangeLabel(set) == checkNotNull(set.oneRmChange).toLabel())
    }

    @Test
    fun `keeps top-set 1RM on the trend when work-set average is missing`() {
        val top = ExerciseSet(
            catalogExercise("bench-press"),
            Weight.kilograms(80).toLoggedLoad(),
            8,
            SetState.Completed(),
        )
        val unloaded = ExerciseSet(
            catalogExercise("bench-press"),
            null,
            8,
            SetState.Completed(),
        )
        val points = listOf(
            ExerciseSessionLog(
                startedAt = LocalDateTime.of(2026, 10, 1, 18, 0),
                planName = "Full Body B",
                topSet = top,
                workSets = listOf(unloaded),
            ),
        ).toOneRmTrend()

        assert(points.single().oneRm == top.oneRm)
        assert(points.single().averageOneRm == null)
        assert(
            oneRmTrendPopupText(points, 0) ==
                "1 Oct  80 kg x 8 · ${top.oneRm?.kilograms} kg",
        )
        assert(completeAverageValues(points) == null)
        assert(
            oneRmTrendCaption(points, hasPersonalRecord = false) ==
                "Last 3 months · top-set 1RM",
        )
        assert(
            oneRmTrendCaption(
                points,
                hasPersonalRecord = false,
                historyWindow = ExerciseHistoryWindow.LastTwelveSessions,
            ) == "Last 12 sessions · top-set 1RM",
        )
        assert(ExerciseHistoryWindow.LastThreeMonths.label() == "Last 3 months")
        assert(
            ExerciseHistoryWindow.LastThreeMonths.emptyHistoryMessage() ==
                "No working sets in the last 3 months.",
        )
        assert(ExerciseHistoryWindow.LastTwelveSessions.label() == "Last 12 sessions")
        assert(
            ExerciseHistoryWindow.LastTwelveSessions.emptyHistoryMessage() ==
                "No working sets in the last 12 sessions.",
        )
    }

    @Test
    fun `estimated 1RM header names the record estimate and its load`() {
        val oneRm = Weight.kilograms(estimateOneRmKg(45f, 12))
        assert(
            PersonalRecordHighlight(oneRm, "45", 12).label() ==
                "PR ${oneRm.kilograms} kg · 45 kg x 12",
        )
    }

    private fun benchDetailsUi(): ExerciseDetailsUiState.Content {
        val older = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = LocalDateTime.of(2026, 8, 10, 18, 0),
            exercises = listOf(
                completedExercise("bench-press", 50f to 5, 45f to 12).copy(
                    warmupSets = listOf(
                        ExerciseSet(
                            exerciseDefinition = catalogExercise("bench-press"),
                            weight = Weight.kilograms(200).toLoggedLoad(),
                            reps = 1,
                            setState = SetState.Completed(),
                        ),
                    ),
                ),
            ),
        )
        val newer = completedSession(
            planId = "full-body-b",
            planName = "Full Body B",
            startedAt = LocalDateTime.of(2026, 10, 1, 18, 0),
            exercises = listOf(
                completedExercise("bench-press", 80f to 8).copy(
                    warmupSets = listOf(
                        ExerciseSet(
                            exerciseDefinition = catalogExercise("bench-press"),
                            weight = Weight.kilograms(40).toLoggedLoad(),
                            reps = 5,
                            setState = SetState.Completed(),
                        ),
                    ),
                ),
            ),
        )
        val now = LocalDateTime.of(2026, 10, 22, 18, 0)
        return catalogExercise("bench-press").toDetailsUi(
            listOf(older, newer).exercisePerformance("bench-press", now),
            now,
        )
    }

    private fun averageOneRm(vararg kilograms: Float): Weight =
        Weight.kilograms((kilograms.map { it.toDouble() }.average()).toFloat())

    private fun benchSession(startedAt: LocalDateTime, vararg weightAndReps: Pair<Float, Int>) =
        completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = startedAt,
            exercises = listOf(completedExercise("bench-press", *weightAndReps)),
        )

    private fun assistedSession(
        startedAt: LocalDateTime,
        bodyWeightKg: Float?,
        vararg assistAndReps: Pair<Float?, Int>,
    ) = completedSession(
        planId = "full-body-a",
        planName = "Full Body A",
        startedAt = startedAt,
        exercises = listOf(
            completedAssistedExercise("assisted-pull-ups", bodyWeightKg, *assistAndReps),
        ),
    )

    private fun oneRm(kg: Float, reps: Int): Weight = Weight.kilograms(estimateOneRmKg(kg, reps))
}
