package dev.sanastasov.bybon.workout.ui.library

import dev.sanastasov.bybon.workout.data.FakeWorkoutsRepository
import dev.sanastasov.bybon.workout.data.completedExercise
import dev.sanastasov.bybon.workout.data.completedSession
import dev.sanastasov.bybon.workout.domain.BodyPart
import dev.sanastasov.bybon.workout.domain.Equipment
import dev.sanastasov.bybon.workout.domain.SetState
import dev.sanastasov.bybon.workout.domain.WorkoutExercise
import dev.sanastasov.bybon.workout.domain.WorkoutSession
import dev.sanastasov.bybon.workout.domain.catalogExercise
import dev.sanastasov.bybon.workout.domain.catalogExercises
import dev.sanastasov.bybon.workout.domain.fullBodyA
import dev.sanastasov.bybon.workout.domain.label
import dev.sanastasov.bybon.workout.domain.libraryUrl
import java.time.LocalDateTime
import kotlin.test.assertFailsWith
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ExerciseLibraryViewModelTest {

    @Test
    fun `loads grouped exercises from the repository`() = runTest {
        val viewModel = viewModel()

        val state = viewModel.uiState.first { it.groups.isNotEmpty() }

        val stockedGroups = BodyPart.entries.filter { group ->
            catalogExercises.any { it.bodyPart == group }
        }
        val firstExercise = catalogExercises.first { it.bodyPart == stockedGroups.first() }
        assert(state.groups.map { it.bodyPart } == stockedGroups)
        assert(state.groups.first().exercises.first().name == firstExercise.name)
        assert(state.groups.first().exercises.first().equipment == firstExercise.equipment)
        assert(
            state.groups.first().exercises.first().equipmentLabel == firstExercise.equipment?.label,
        )
        assert(
            state.groups.first().exercises.first().imageUrl == firstExercise.images?.libraryUrl,
        )
        assert(!state.addEnabled)
        assert(state.groups.flatMap { it.exercises }.none { it.selected })
        assert(!state.showClearBodyParts)
        assert(!state.showClearEquipment)
        assert(!state.showEmptyState)
        assert(state.existingHeader == "Already added")
        assert(
            state.existingExercises.map { it.id } == fullBodyA.sets.map { it.exercise.id },
        )
        assert(state.existingExercises.none { it.selectable })
        assert(
            state.groups.flatMap { it.exercises }.none { exercise ->
                exercise.id in fullBodyA.sets.map { it.exercise.id }
            },
        )
    }

    @Test
    fun `orders exercises performed more often first within a muscle group`() = runTest {
        val curl = catalogExercise("incline-db-curl")
        val machineCurl = catalogExercise("machine-bicep-curl")
        val unfinishedCurl = completedExercise("incline-db-curl", 12f to 12).notStarted()
        val viewModel = ExerciseLibraryViewModel(
            existingExerciseIds = emptyList(),
            repository = FakeWorkoutsRepository(
                initialExercises = listOf(curl, machineCurl),
                initialSessions = listOf(
                    armsSession(
                        LocalDateTime.of(2026, 1, 1, 10, 0),
                        completedExercise("machine-bicep-curl", 20f to 10),
                    ),
                    armsSession(
                        LocalDateTime.of(2026, 1, 3, 10, 0),
                        completedExercise("machine-bicep-curl", 22f to 10),
                    ),
                    armsSession(
                        LocalDateTime.of(2026, 1, 2, 10, 0),
                        completedExercise("incline-db-curl", 12f to 12),
                    ),
                    armsSession(
                        LocalDateTime.of(2026, 1, 4, 10, 0),
                        unfinishedCurl,
                    ),
                    armsSession(
                        LocalDateTime.of(2026, 1, 5, 10, 0),
                        unfinishedCurl,
                    ),
                ),
            ),
            coroutineScope = backgroundScope,
        )

        val state = viewModel.uiState.first { it.groups.singleOrNull()?.exercises?.size == 2 }

        assert(state.groups.single().bodyPart == BodyPart.UpperArms)
        assert(
            state.groups.single().exercises.map { it.id } ==
                listOf("machine-bicep-curl", "incline-db-curl"),
        )
    }

    @Test
    fun `toggling an exercise selects it and enables add`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }

        viewModel.onAction(ExerciseLibraryAction.OnToggleExercise("incline-db-curl"))

        val state = viewModel.uiState.first { it.addEnabled }
        assert(state.exercise("incline-db-curl").selected)
        assert(state.exercise("incline-db-curl").selectable)
        assert(state.selectedExerciseId == "incline-db-curl")
        assert(state.existingExercises.last().id == "incline-db-curl")
        assert(state.groups.flatMap { it.exercises }.none { it.id == "incline-db-curl" })
    }

    @Test
    fun `toggling the selected exercise clears the selection`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }
        viewModel.onAction(ExerciseLibraryAction.OnToggleExercise("incline-db-curl"))
        viewModel.uiState.first { it.addEnabled }

        viewModel.onAction(ExerciseLibraryAction.OnToggleExercise("incline-db-curl"))

        val state = viewModel.uiState.first { !it.addEnabled && it.groups.isNotEmpty() }
        assert(!state.exercise("incline-db-curl").selected)
        assert(state.groups.flatMap { it.exercises }.any { it.id == "incline-db-curl" })
        assert(state.existingExercises.none { it.id == "incline-db-curl" })
    }

    @Test
    fun `toggling another exercise moves the selection`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }
        viewModel.onAction(ExerciseLibraryAction.OnToggleExercise("incline-db-curl"))
        viewModel.uiState.first { it.addEnabled }

        viewModel.onAction(ExerciseLibraryAction.OnToggleExercise("incline-db-press"))

        val state = viewModel.uiState.first { it.exercise("incline-db-press").selected }
        assert(state.addEnabled)
        assert(!state.exercise("incline-db-curl").selected)
        assert(state.existingExercises.last().id == "incline-db-press")
        assert(state.groups.flatMap { it.exercises }.any { it.id == "incline-db-curl" })
        assert(state.groups.flatMap { it.exercises }.none { it.id == "incline-db-press" })
    }

    @Test
    fun `adding the selected exercise emits the picked id`() = runTest {
        val repository = FakeWorkoutsRepository(
            initialPlans = listOf(fullBodyA),
            initialExercises = catalogExercises,
        )
        val viewModel = ExerciseLibraryViewModel(
            fullBodyA.sets.map { it.exercise.id },
            repository,
            backgroundScope,
        )
        viewModel.uiState.first { it.groups.isNotEmpty() }
        viewModel.onAction(ExerciseLibraryAction.OnToggleExercise("incline-db-curl"))
        viewModel.uiState.first { it.addEnabled }

        viewModel.onAction(ExerciseLibraryAction.OnAddExercise("incline-db-curl"))

        assert(
            viewModel.effects.first() ==
                ExerciseLibraryEffect.ExercisePicked("incline-db-curl"),
        )
        assert(repository.workoutPlans().first() == listOf(fullBodyA))
    }

    @Test
    fun `opening details emits the exercise id without picking it`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }

        viewModel.onAction(ExerciseLibraryAction.OnOpenExerciseDetails("bench-press"))

        assert(
            viewModel.effects.first() ==
                ExerciseLibraryEffect.OpenExerciseDetails("bench-press"),
        )
        val state = viewModel.uiState.value
        assert(!state.addEnabled)
        assert(state.selectedExerciseId == null)
    }

    @Test
    fun `adding an already added exercise is rejected`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }
        val error = assertFailsWith<IllegalStateException> {
            viewModel.onAction(ExerciseLibraryAction.OnAddExercise("bench-press"))
        }
        assert(error.message == "Exercise bench-press is already added")
    }

    @Test
    fun `toggling an existing exercise does not select it`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }

        viewModel.onAction(ExerciseLibraryAction.OnToggleExercise("bench-press"))

        val state = viewModel.uiState.first { it.existingExercises.isNotEmpty() }
        assert(!state.addEnabled)
        assert(state.selectedExerciseId == null)
        assert(state.existingExercises.none { it.selected })
        assert(state.existingExercises.any { it.id == "bench-press" && !it.selectable })
        assert(state.groups.flatMap { it.exercises }.none { it.id == "bench-press" })
    }

    @Test
    fun `toggling a muscle group chip keeps matching groups`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }

        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(
                ExerciseLibraryFilterId.BodyPartFilter(BodyPart.UpperArms),
            ),
        )

        val state = viewModel.uiState.first { it.groups.size == 1 }
        assert(state.groups.single().bodyPart == BodyPart.UpperArms)
        val armsChip = state.bodyPartChips.single {
            it.id == ExerciseLibraryFilterId.BodyPartFilter(BodyPart.UpperArms)
        }
        assert(armsChip.selected)
        assert(state.showClearBodyParts)
        assert(!state.showClearEquipment)
        assert(!state.showEmptyState)
    }

    @Test
    fun `muscle group chips of the same category are OR`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }

        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(
                ExerciseLibraryFilterId.BodyPartFilter(BodyPart.UpperArms),
            ),
        )
        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(
                ExerciseLibraryFilterId.BodyPartFilter(BodyPart.UpperLegs),
            ),
        )

        val expectedGroups = listOf(BodyPart.UpperLegs, BodyPart.UpperArms)
        val state = viewModel.uiState.first { state ->
            state.groups.map { it.bodyPart } == expectedGroups
        }
        assert(state.groups.flatMap { it.exercises }.any { it.id == "incline-db-curl" })
        assert(state.groups.flatMap { it.exercises }.any { it.id == "leg-press" })
        assert(state.groups.flatMap { it.exercises }.none { it.id == "bench-press" })
        assert(state.groups.flatMap { it.exercises }.none { it.id == "squat" })
    }

    @Test
    fun `muscle group and equipment chips are AND`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }

        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(
                ExerciseLibraryFilterId.BodyPartFilter(BodyPart.UpperArms),
            ),
        )
        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(
                ExerciseLibraryFilterId.EquipmentFilter(Equipment.Dumbbell),
            ),
        )

        val state = viewModel.uiState.first { current ->
            val exercises = current.groups.singleOrNull()?.exercises.orEmpty()
            exercises.isNotEmpty() &&
                exercises.all { it.equipment == Equipment.Dumbbell } &&
                exercises.any { it.id == "incline-db-curl" }
        }
        assert(state.groups.single().bodyPart == BodyPart.UpperArms)
        assert(state.groups.single().exercises.none { it.id == "machine-bicep-curl" })
        assert(state.existingExercises.any { it.id == "db-skull-crusher" && !it.selectable })
    }

    @Test
    fun `toggling a selected chip removes that filter`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }
        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(
                ExerciseLibraryFilterId.BodyPartFilter(BodyPart.UpperArms),
            ),
        )
        viewModel.uiState.first { it.groups.size == 1 }

        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(
                ExerciseLibraryFilterId.BodyPartFilter(BodyPart.UpperArms),
            ),
        )

        val state = viewModel.uiState.first { it.groups.size > 1 }
        assert(!state.showClearBodyParts)
        assert(!state.showClearEquipment)
    }

    @Test
    fun `clearing a row removes only that row's filters`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }
        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(
                ExerciseLibraryFilterId.BodyPartFilter(BodyPart.UpperArms),
            ),
        )
        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(
                ExerciseLibraryFilterId.EquipmentFilter(Equipment.Dumbbell),
            ),
        )
        viewModel.uiState.first { state ->
            state.showClearBodyParts && state.showClearEquipment
        }

        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(ExerciseLibraryFilterId.ClearBodyParts),
        )

        val equipmentOnly = viewModel.uiState.first { state ->
            !state.showClearBodyParts && state.showClearEquipment
        }
        val dumbbell = ExerciseLibraryFilterId.EquipmentFilter(Equipment.Dumbbell)
        assert(equipmentOnly.equipmentChips.single { it.selected }.id == dumbbell)
        assert(equipmentOnly.groups.flatMap { it.exercises }.any { it.id == "incline-db-curl" })
        assert(
            equipmentOnly.groups.flatMap { it.exercises }.all {
                it.equipment == Equipment.Dumbbell
            },
        )

        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(ExerciseLibraryFilterId.ClearEquipment),
        )

        val state = viewModel.uiState.first { current ->
            !current.showClearBodyParts && !current.showClearEquipment
        }
        val stockedGroups = BodyPart.entries.filter { group ->
            catalogExercises.any { it.bodyPart == group }
        }
        assert(state.groups.map { it.bodyPart } == stockedGroups)
    }

    @Test
    fun `filters with no matches show the empty state`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }

        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(
                ExerciseLibraryFilterId.BodyPartFilter(BodyPart.LowerArms),
            ),
        )
        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(
                ExerciseLibraryFilterId.EquipmentFilter(Equipment.AssistedBodyWeight),
            ),
        )

        val state = viewModel.uiState.first { it.showEmptyState }
        assert(state.groups.isEmpty())
        assert(state.existingHeader == "Already added")
        assert(state.existingExercises.isNotEmpty())
        val lowerArms = state.bodyPartChips.single {
            it.id == ExerciseLibraryFilterId.BodyPartFilter(BodyPart.LowerArms)
        }
        assert(lowerArms.selected)
        assert(state.showClearBodyParts)
        assert(state.showClearEquipment)
    }

    @Test
    fun `browse mode ignores selection and add`() = runTest {
        val viewModel = ExerciseLibraryViewModel(
            existingExerciseIds = fullBodyA.sets.map { it.exercise.id },
            repository = FakeWorkoutsRepository(
                initialPlans = listOf(fullBodyA),
                initialExercises = catalogExercises,
            ),
            coroutineScope = backgroundScope,
            picker = false,
        )
        val state = viewModel.uiState.first { it.groups.isNotEmpty() }

        assert(!state.picker)
        assert(state.existingHeader == null)
        assert(state.groups.flatMap { it.exercises }.any { it.id == "bench-press" })
        assert(state.groups.flatMap { it.exercises }.none { it.selectable })

        viewModel.onAction(ExerciseLibraryAction.OnToggleExercise("incline-db-curl"))
        assert(!viewModel.uiState.value.addEnabled)
        assert(viewModel.uiState.value.selectedExerciseId == null)

        val error = assertFailsWith<IllegalStateException> {
            viewModel.onAction(ExerciseLibraryAction.OnAddExercise("incline-db-curl"))
        }
        assert(error.message == "Exercise library is browse-only")
    }

    @Test
    fun `search query filters the repository and closing search restores the selection`() =
        runTest {
            val viewModel = viewModel()
            viewModel.uiState.first { it.groups.isNotEmpty() }
            viewModel.onAction(ExerciseLibraryAction.OnToggleExercise("incline-db-curl"))
            viewModel.uiState.first { it.addEnabled }

            viewModel.onAction(ExerciseLibraryAction.OnOpenSearch)
            viewModel.onAction(ExerciseLibraryAction.OnSearchQueryChanged("pectoralis"))

            val filtered = viewModel.uiState.first { state ->
                state.search == ExerciseLibrarySearch.Open("pectoralis") &&
                    state.existingExercises.any { it.id == "bench-press" }
            }
            assert(filtered.groups.flatMap { it.exercises }.none { it.id == "incline-db-curl" })
            assert(filtered.existingExercises.none { it.id == "incline-db-curl" })
            assert(filtered.selectedExerciseId == null)
            assert(!filtered.addEnabled)

            viewModel.onAction(ExerciseLibraryAction.OnCloseSearch)

            val restored = viewModel.uiState.first { state ->
                state.search == ExerciseLibrarySearch.Closed &&
                    state.selectedExerciseId == "incline-db-curl"
            }
            assert(restored.addEnabled)
            assert(restored.existingExercises.last().id == "incline-db-curl")
            assert(restored.existingExercises.last().selected)
            assert(restored.groups.flatMap { it.exercises }.none { it.id == "incline-db-curl" })
        }

    @Test
    fun `a blank search query does not filter`() = runTest {
        val viewModel = viewModel()
        val loaded = viewModel.uiState.first { it.groups.isNotEmpty() }

        viewModel.onAction(ExerciseLibraryAction.OnOpenSearch)
        viewModel.onAction(ExerciseLibraryAction.OnSearchQueryChanged("   "))

        val state = viewModel.uiState.first { it.search == ExerciseLibrarySearch.Open("   ") }
        assert(state.groups.map { it.bodyPart } == loaded.groups.map { it.bodyPart })
        assert(!state.showEmptyState)
    }

    @Test
    fun `search and equipment chips both apply`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }
        viewModel.onAction(ExerciseLibraryAction.OnOpenSearch)
        viewModel.onAction(ExerciseLibraryAction.OnSearchQueryChanged("curl"))
        viewModel.uiState.first { state ->
            val exercises = state.groups.flatMap { it.exercises }
            state.search == ExerciseLibrarySearch.Open("curl") &&
                exercises.any { it.id == "incline-db-curl" } &&
                exercises.any { it.id == "machine-bicep-curl" }
        }

        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(
                ExerciseLibraryFilterId.EquipmentFilter(Equipment.Dumbbell),
            ),
        )

        val state = viewModel.uiState.first { current ->
            val exercises = current.groups.flatMap { it.exercises }
            current.search == ExerciseLibrarySearch.Open("curl") &&
                exercises.any { it.id == "incline-db-curl" } &&
                exercises.none { it.id == "machine-bicep-curl" }
        }
        assert(state.search == ExerciseLibrarySearch.Open("curl"))
        assert(state.groups.flatMap { it.exercises }.all { it.equipment == Equipment.Dumbbell })
    }

    @Test
    fun `a search with no matches shows the empty state`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }
        viewModel.onAction(ExerciseLibraryAction.OnOpenSearch)
        viewModel.onAction(ExerciseLibraryAction.OnSearchQueryChanged("zzzz-not-an-exercise"))

        val state = viewModel.uiState.first {
            it.showEmptyState && it.search == ExerciseLibrarySearch.Open("zzzz-not-an-exercise")
        }
        assert(state.groups.isEmpty())
        assert(state.existingExercises.isEmpty())
        assert(!state.showClearBodyParts)
        assert(!state.showClearEquipment)
    }

    @Test
    fun `selected exercise stays enabled after it is filtered out`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.first { it.groups.isNotEmpty() }
        viewModel.onAction(ExerciseLibraryAction.OnToggleExercise("incline-db-curl"))
        viewModel.uiState.first { it.addEnabled }

        viewModel.onAction(
            ExerciseLibraryAction.OnToggleFilter(
                ExerciseLibraryFilterId.BodyPartFilter(BodyPart.Chest),
            ),
        )

        val state = viewModel.uiState.first {
            it.groups.singleOrNull()?.bodyPart == BodyPart.Chest
        }
        assert(state.selectedExerciseId == "incline-db-curl")
        assert(state.addEnabled)
        assert(state.existingExercises.last().id == "incline-db-curl")
        assert(state.existingExercises.last().selected)
        assert(state.groups.flatMap { it.exercises }.none { it.id == "incline-db-curl" })
    }

    @Test
    fun `replace mode shows the current exercise as not selectable`() = runTest {
        val viewModel = replaceViewModel()

        val state = viewModel.uiState.first { it.replacingExercise != null }

        assert(state.replaceExerciseId == "bench-press")
        assert(state.replacingHeader == "Replacing")
        assert(state.replacingExercise?.id == "bench-press")
        assert(state.replacingExercise?.highlighted == true)
        assert(state.replacingExercise?.selectable == false)
        assert(state.confirmLabel == "Replace exercise")
        assert(!state.confirmEnabled)
        assert(state.existingExercises.none { it.id == "bench-press" })
        assert(state.existingExercises.isNotEmpty())
        assert(state.existingExercises.none { it.selectable })
        assert(state.groups.flatMap { it.exercises }.none { it.id == "bench-press" })
    }

    @Test
    fun `replace mode ignores toggling the current or already added exercise`() = runTest {
        val viewModel = replaceViewModel()
        viewModel.uiState.first { it.replacingExercise != null }

        viewModel.onAction(ExerciseLibraryAction.OnToggleExercise("bench-press"))
        viewModel.onAction(ExerciseLibraryAction.OnToggleExercise("squat"))

        val state = viewModel.uiState.value
        assert(!state.confirmEnabled)
        assert(state.selectedExerciseId == null)
        assert(state.replacingExercise?.id == "bench-press")
        assert(state.existingExercises.none { it.selected })
    }

    @Test
    fun `replace mode enables confirm after selecting a new exercise`() = runTest {
        val viewModel = replaceViewModel()
        viewModel.uiState.first { it.replacingExercise != null }

        viewModel.onAction(ExerciseLibraryAction.OnToggleExercise("incline-db-curl"))

        val state = viewModel.uiState.first { it.confirmEnabled }
        assert(state.selectedExerciseId == "incline-db-curl")
        assert(state.confirmLabel == "Replace exercise")
        assert(state.exercise("incline-db-curl").selected)
        assert(state.groups.flatMap { it.exercises }.any { it.id == "incline-db-curl" })
        assert(state.existingExercises.none { it.selectable || it.selected })
        assert(state.replacingExercise?.id == "bench-press")
    }

    @Test
    fun `confirming a replacement emits the picked id`() = runTest {
        val viewModel = replaceViewModel()
        viewModel.uiState.first { it.replacingExercise != null }
        viewModel.onAction(ExerciseLibraryAction.OnToggleExercise("incline-db-curl"))
        viewModel.uiState.first { it.confirmEnabled }

        viewModel.onAction(ExerciseLibraryAction.OnAddExercise("incline-db-curl"))

        assert(
            viewModel.effects.first() ==
                ExerciseLibraryEffect.ExercisePicked("incline-db-curl"),
        )
    }

    @Test
    fun `replacing with the current exercise is rejected`() = runTest {
        val viewModel = replaceViewModel()
        viewModel.uiState.first { it.replacingExercise != null }

        val error = assertFailsWith<IllegalStateException> {
            viewModel.onAction(ExerciseLibraryAction.OnAddExercise("bench-press"))
        }
        assert(error.message == "Exercise bench-press is already added")
    }

    private fun armsSession(startedAt: LocalDateTime, exercise: WorkoutExercise): WorkoutSession =
        completedSession(
            planId = "arms",
            planName = "Arms",
            startedAt = startedAt,
            exercises = listOf(exercise),
        )

    private fun WorkoutExercise.notStarted(): WorkoutExercise = copy(
        sets = sets.map { set -> set.copy(setState = SetState.NotStated) },
    )

    private fun TestScope.viewModel(
        repository: FakeWorkoutsRepository = FakeWorkoutsRepository(
            initialPlans = listOf(fullBodyA),
            initialExercises = catalogExercises,
        ),
    ) = ExerciseLibraryViewModel(
        fullBodyA.sets.map { it.exercise.id },
        repository,
        backgroundScope,
    )

    private fun TestScope.replaceViewModel() = ExerciseLibraryViewModel(
        existingExerciseIds = fullBodyA.sets.map { it.exercise.id },
        repository = FakeWorkoutsRepository(
            initialPlans = listOf(fullBodyA),
            initialExercises = catalogExercises,
        ),
        coroutineScope = backgroundScope,
        replaceExerciseId = "bench-press",
    )

    private fun ExerciseLibraryUiState.exercise(id: String) =
        (listOfNotNull(replacingExercise) + existingExercises + groups.flatMap { it.exercises })
            .first { it.id == id }
}
