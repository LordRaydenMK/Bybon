package dev.sanastasov.bybon.workout.ui.library

import dev.sanastasov.bybon.workout.domain.BodyPart
import dev.sanastasov.bybon.workout.domain.Equipment
import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.ExerciseImages
import dev.sanastasov.bybon.workout.domain.Mechanic
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Test

class ExerciseLibraryUiTest {

    @Test
    fun `groups exercises by body part in enum order and skips empty groups`() {
        val chest = ExerciseDefinition(
            "bench",
            "Bench",
            BodyPart.Chest,
            Equipment.Barbell,
            Mechanic.Compound,
        )
        val arms = ExerciseDefinition(
            "curl",
            "Curl",
            BodyPart.UpperArms,
            Equipment.Dumbbell,
            Mechanic.Isolation,
        )
        val core = ExerciseDefinition(
            "plank",
            "Plank",
            BodyPart.Core,
            Equipment.Bodyweight,
            Mechanic.Isolation,
        )
        val groups = listOf(chest, core, arms).groupedByBodyPart()

        assert(
            groups.map { it.bodyPart } == listOf(
                BodyPart.UpperArms,
                BodyPart.Chest,
                BodyPart.Core,
            ),
        )
        assert(groups[0].exercises.single().name == "Curl")
        assert(groups[1].exercises.single().name == "Bench")
        assert(groups[2].exercises.single().name == "Plank")
    }

    @Test
    fun `keeps catalog order within a body part`() {
        val first = ExerciseDefinition(
            "curl-db",
            "Curl DB",
            BodyPart.UpperArms,
            Equipment.Dumbbell,
            Mechanic.Isolation,
        )
        val second = ExerciseDefinition(
            "curl-machine",
            "Curl Machine",
            BodyPart.UpperArms,
            Equipment.Machine,
            Mechanic.Isolation,
        )
        val groups = listOf(first, second).groupedByBodyPart()

        assert(groups.single().exercises.map { it.id } == listOf("curl-db", "curl-machine"))
    }

    @Test
    fun `assisted equipment uses a short label`() {
        val pullUp = ExerciseDefinition(
            "assisted-pull-ups",
            "Pull Up (assisted)",
            BodyPart.Back,
            Equipment.AssistedBodyWeight,
            Mechanic.Compound,
        )

        val item = listOf(pullUp).groupedByBodyPart().single().exercises.single()
        assert(item.equipment == Equipment.AssistedBodyWeight)
        assert(item.equipmentLabel == "Assisted")
    }

    @Test
    fun `other equipment uses the enum name`() {
        val bench = ExerciseDefinition(
            "bench-press",
            "Barbell Bench Press",
            BodyPart.Chest,
            Equipment.Barbell,
            Mechanic.Compound,
        )

        val item = listOf(bench).groupedByBodyPart().single().exercises.single()
        assert(item.equipment == Equipment.Barbell)
        assert(item.equipmentLabel == "Barbell")
        assert(item.imageUrl == null)
    }

    @Test
    fun `uses the peak or main image as the library thumbnail`() {
        val bench = ExerciseDefinition(
            "bench-press",
            "Barbell Bench Press",
            BodyPart.Chest,
            Equipment.Barbell,
            Mechanic.Compound,
            images = ExerciseImages.StartAndPeak(
                "https://example.test/bench-start.webp".toHttpUrl(),
                "https://example.test/bench-peak.webp".toHttpUrl(),
            ),
        )
        val plank = ExerciseDefinition(
            "high-plank",
            "High Plank",
            BodyPart.Core,
            Equipment.Bodyweight,
            Mechanic.Isolation,
            images = ExerciseImages.Main("https://example.test/plank-main.webp".toHttpUrl()),
        )

        val items = listOf(bench, plank).groupedByBodyPart().flatMap { it.exercises }
        val benchItem = items.single { it.id == "bench-press" }
        val plankItem = items.single { it.id == "high-plank" }
        assert(benchItem.imageUrl == "https://example.test/bench-peak.webp".toHttpUrl())
        assert(plankItem.imageUrl == "https://example.test/plank-main.webp".toHttpUrl())
    }

    @Test
    fun `marks only the selected exercise`() {
        val chest = ExerciseDefinition(
            "bench",
            "Bench",
            BodyPart.Chest,
            Equipment.Barbell,
            Mechanic.Compound,
        )
        val arms = ExerciseDefinition(
            "curl",
            "Curl",
            BodyPart.UpperArms,
            Equipment.Dumbbell,
            Mechanic.Isolation,
        )
        val groups = listOf(chest, arms).groupedByBodyPart("curl")

        assert(groups[0].exercises.single().selected)
        assert(!groups[1].exercises.single().selected)
    }

    @Test
    fun `addEnabled is true when an exercise is selected`() {
        val curl = ExerciseDefinition(
            "curl",
            "Curl",
            BodyPart.UpperArms,
            Equipment.Dumbbell,
            Mechanic.Isolation,
        )
        val state = listOf(curl).toLibraryUiState("curl")

        assert(state.addEnabled)
        assert(state.confirmEnabled)
        assert(state.confirmLabel == "Add exercise")
        assert(state.selectedExerciseId == "curl")
        assert(!state.showEmptyState)
        assert(state.replacingHeader == null)
        assert(state.replacing == null)
    }

    @Test
    fun `addEnabled is false when nothing is selected`() {
        val curl = ExerciseDefinition(
            "curl",
            "Curl",
            BodyPart.UpperArms,
            Equipment.Dumbbell,
            Mechanic.Isolation,
        )
        val state = listOf(curl).toLibraryUiState()

        assert(!state.addEnabled)
        assert(state.selectedExerciseId == null)
        assert(!state.groups.single().exercises.single().selected)
        assert(!state.showClearBodyParts)
        assert(!state.showClearEquipment)
        assert(!state.showEmptyState)
    }

    @Test
    fun `default chips include every muscle group and equipment`() {
        val filters = ExerciseLibraryFilters()

        assert(
            filters.toBodyPartChips().map { it.id } == BodyPart.entries.map {
                ExerciseLibraryFilterId.BodyPartFilter(it)
            },
        )
        assert(
            filters.toEquipmentChips().map { it.id } == Equipment.entries.map {
                ExerciseLibraryFilterId.EquipmentFilter(it)
            },
        )
        assert(filters.toBodyPartChips().none { it.selected })
        assert(filters.toEquipmentChips().none { it.selected })
        val assisted = filters.toEquipmentChips().single {
            it.id == ExerciseLibraryFilterId.EquipmentFilter(Equipment.AssistedBodyWeight)
        }
        assert(assisted.label == "Assisted")
    }

    @Test
    fun `selecting a muscle group marks only that chip`() {
        val filters = ExerciseLibraryFilters(bodyParts = setOf(BodyPart.UpperArms))

        val arms = filters.toBodyPartChips().single {
            it.id == ExerciseLibraryFilterId.BodyPartFilter(BodyPart.UpperArms)
        }
        assert(arms.selected)
        assert(filters.toBodyPartChips().filter { it.selected }.single().id == arms.id)
        assert(filters.toEquipmentChips().none { it.selected })
    }

    @Test
    fun `toggling a selected chip deselects it`() {
        val filters = ExerciseLibraryFilters(bodyParts = setOf(BodyPart.UpperArms))
            .toggle(ExerciseLibraryFilterId.BodyPartFilter(BodyPart.UpperArms))

        assert(filters == ExerciseLibraryFilters())
    }

    @Test
    fun `matching with no filters returns every exercise`() {
        val exercises = listOf(curl, bench, squat)

        assert(exercises.matching(ExerciseLibraryFilters()) == exercises)
    }

    @Test
    fun `muscle group chips are OR`() {
        val matches = listOf(curl, bench, squat).matching(
            ExerciseLibraryFilters(bodyParts = setOf(BodyPart.UpperArms, BodyPart.UpperLegs)),
        )

        assert(matches == listOf(curl, squat))
    }

    @Test
    fun `equipment chips are OR`() {
        val matches = listOf(curl, bench, squat).matching(
            ExerciseLibraryFilters(equipment = setOf(Equipment.Dumbbell, Equipment.Barbell)),
        )

        assert(matches == listOf(curl, bench, squat))
    }

    @Test
    fun `muscle group and equipment chips are AND`() {
        val matches = listOf(curl, machineCurl, bench, squat).matching(
            ExerciseLibraryFilters(
                bodyParts = setOf(BodyPart.UpperArms),
                equipment = setOf(Equipment.Dumbbell),
            ),
        )

        assert(matches == listOf(curl))
    }

    @Test
    fun `empty matching filters show the empty state`() {
        val state = listOf(curl, bench).toLibraryUiState(
            filters = ExerciseLibraryFilters(bodyParts = setOf(BodyPart.Core)),
        )

        assert(state.groups.isEmpty())
        assert(state.showEmptyState)
        assert(state.showClearBodyParts)
        assert(!state.showClearEquipment)
        val core = state.bodyPartChips.single {
            it.id == ExerciseLibraryFilterId.BodyPartFilter(BodyPart.Core)
        }
        assert(core.selected)
        assert(state.equipmentChips.none { it.selected })
    }

    @Test
    fun `selected exercise remains selected in state when filtered out`() {
        val state = listOf(curl, bench).toLibraryUiState(
            selectedExerciseId = "curl",
            filters = ExerciseLibraryFilters(bodyParts = setOf(BodyPart.Chest)),
        )

        assert(state.selectedExerciseId == "curl")
        assert(state.addEnabled)
        assert(state.existingExercises.single().id == "curl")
        assert(state.existingExercises.single().selected)
        assert(state.groups.single().exercises.none { it.selected })
        assert(state.groups.single().exercises.none { it.id == "curl" })
    }

    @Test
    fun `existing exercises appear under already added and leave muscle groups`() {
        val state = listOf(curl, bench, squat).toLibraryUiState(
            existingExerciseIds = listOf("bench"),
        )

        assert(state.existingHeader == "Already added")
        assert(state.existingExercises.single().id == "bench")
        assert(state.existingExercises.single().name == "Bench")
        assert(!state.existingExercises.single().selectable)
        assert(!state.existingExercises.single().selected)
        assert(
            state.groups.map { it.bodyPart } == listOf(BodyPart.UpperLegs, BodyPart.UpperArms),
        )
        assert(state.groups.flatMap { it.exercises }.none { it.id == "bench" })
    }

    @Test
    fun `selected catalog exercise is appended to existing and can be unchecked`() {
        val state = listOf(curl, bench, squat).toLibraryUiState(
            selectedExerciseId = "curl",
            existingExerciseIds = listOf("bench"),
        )

        assert(state.existingExercises.map { it.id } == listOf("bench", "curl"))
        assert(!state.existingExercises[0].selectable)
        assert(!state.existingExercises[0].selected)
        assert(state.existingExercises[1].selectable)
        assert(state.existingExercises[1].selected)
        assert(state.groups.flatMap { it.exercises }.none { it.id == "curl" })
        assert(state.addEnabled)
    }

    @Test
    fun `selecting an existing exercise is ignored`() {
        val state = listOf(curl, bench).toLibraryUiState(
            selectedExerciseId = "bench",
            existingExerciseIds = listOf("bench"),
        )

        assert(state.selectedExerciseId == null)
        assert(!state.addEnabled)
        assert(state.existingExercises.single().id == "bench")
        assert(!state.existingExercises.single().selectable)
        assert(!state.existingExercises.single().selected)
        assert(state.groups.single().exercises.single().id == "curl")
    }

    @Test
    fun `empty matching filters still show existing exercises`() {
        val state = listOf(curl, bench).toLibraryUiState(
            filters = ExerciseLibraryFilters(bodyParts = setOf(BodyPart.Core)),
            existingExerciseIds = listOf("bench"),
        )

        assert(state.showEmptyState)
        assert(state.groups.isEmpty())
        assert(state.existingHeader == "Already added")
        assert(state.existingExercises.single().id == "bench")
    }

    @Test
    fun `browse mode lists every exercise without selection chrome`() {
        val state = listOf(curl, bench, squat).toLibraryUiState(
            selectedExerciseId = "curl",
            existingExerciseIds = listOf("bench"),
            picker = false,
        )

        assert(!state.picker)
        assert(!state.addEnabled)
        assert(state.selectedExerciseId == null)
        assert(state.existingHeader == null)
        assert(state.existingExercises.isEmpty())
        assert(
            state.groups.flatMap { it.exercises }.map { it.id }.toSet() ==
                setOf("curl", "bench", "squat"),
        )
        assert(state.groups.flatMap { it.exercises }.none { it.selectable })
        assert(state.groups.flatMap { it.exercises }.none { it.selected })
    }

    @Test
    fun `an active search with no groups shows the empty state`() {
        val state = emptyList<ExerciseDefinition>().toLibraryUiState(
            search = ExerciseLibrarySearch.Open("curl"),
        )

        assert(state.showEmptyState)
        assert(state.search == ExerciseLibrarySearch.Open("curl"))
        assert(!state.showClearBodyParts)
        assert(!state.showClearEquipment)
    }

    @Test
    fun `a blank search query does not show the empty state`() {
        val state = listOf(curl).toLibraryUiState(
            search = ExerciseLibrarySearch.Open("   "),
        )

        assert(!state.showEmptyState)
        assert(state.groups.single().exercises.single().id == "curl")
    }

    @Test
    fun `a selected exercise missing from the list is not offered`() {
        val state = listOf(bench).toLibraryUiState(selectedExerciseId = "curl")

        assert(state.selectedExerciseId == null)
        assert(!state.addEnabled)
        assert(state.existingExercises.isEmpty())
        assert(state.groups.single().exercises.single().id == "bench")
    }

    @Test
    fun `clearing muscle groups keeps equipment filters`() {
        val filters = ExerciseLibraryFilters(
            bodyParts = setOf(BodyPart.UpperArms),
            equipment = setOf(Equipment.Dumbbell),
        ).toggle(ExerciseLibraryFilterId.ClearBodyParts)

        assert(filters == ExerciseLibraryFilters(equipment = setOf(Equipment.Dumbbell)))
    }

    @Test
    fun `clearing equipment keeps muscle group filters`() {
        val filters = ExerciseLibraryFilters(
            bodyParts = setOf(BodyPart.UpperArms),
            equipment = setOf(Equipment.Dumbbell),
        ).toggle(ExerciseLibraryFilterId.ClearEquipment)

        assert(filters == ExerciseLibraryFilters(bodyParts = setOf(BodyPart.UpperArms)))
    }

    @Test
    fun `replace mode highlights the current exercise under replacing`() {
        val state = listOf(curl, bench, squat).toLibraryUiState(
            existingExerciseIds = listOf("bench", "squat"),
            replaceExerciseId = "bench",
        )

        assert(state.replacing?.exerciseId == "bench")
        assert(state.replacingHeader == "Replacing")
        assert(state.replacing?.exercise?.id == "bench")
        assert(state.replacing?.exercise?.name == "Bench")
        assert(state.replacing?.exercise?.highlighted == true)
        assert(state.replacing?.exercise?.selectable == false)
        assert(state.replacing?.exercise?.selected == false)
        assert(state.existingHeader == "Already added")
        assert(state.existingExercises.single().id == "squat")
        assert(!state.existingExercises.single().selectable)
        assert(state.groups.flatMap { it.exercises }.none { it.id == "bench" })
        assert(state.groups.flatMap { it.exercises }.none { it.id == "squat" })
        assert(state.groups.flatMap { it.exercises }.single().id == "curl")
        assert(state.confirmLabel == "Replace exercise")
        assert(!state.confirmEnabled)
        assert(!state.addEnabled)
        assert(state.isExisting("bench"))
        assert(state.isExisting("squat"))
        assert(!state.isExisting("curl"))
    }

    @Test
    fun `replace mode enables confirm only after a new exercise is selected`() {
        val unselected = listOf(curl, bench, squat).toLibraryUiState(
            existingExerciseIds = listOf("bench", "squat"),
            replaceExerciseId = "bench",
        )
        val selected = listOf(curl, bench, squat).toLibraryUiState(
            selectedExerciseId = "curl",
            existingExerciseIds = listOf("bench", "squat"),
            replaceExerciseId = "bench",
        )

        assert(!unselected.confirmEnabled)
        assert(selected.confirmEnabled)
        assert(selected.selectedExerciseId == "curl")
        assert(selected.existingExercises.map { it.id } == listOf("squat"))
        assert(selected.existingExercises.none { it.selectable || it.selected })
        val selectedCurl = selected.groups.flatMap { it.exercises }.single { it.id == "curl" }
        assert(selectedCurl.selected)
        assert(selectedCurl.selectable)
        assert(selected.replacing?.exercise?.id == "bench")
        assert(selected.confirmLabel == "Replace exercise")
    }

    @Test
    fun `selecting the replacing exercise is ignored`() {
        val state = listOf(curl, bench).toLibraryUiState(
            selectedExerciseId = "bench",
            existingExerciseIds = listOf("bench"),
            replaceExerciseId = "bench",
        )

        assert(state.selectedExerciseId == null)
        assert(!state.confirmEnabled)
        assert(state.replacing?.exercise?.id == "bench")
        assert(state.existingExercises.isEmpty())
        assert(state.groups.single().exercises.single().id == "curl")
    }

    @Test
    fun `replace mode still rejects other already added exercises`() {
        val state = listOf(curl, bench, squat).toLibraryUiState(
            selectedExerciseId = "squat",
            existingExerciseIds = listOf("bench", "squat"),
            replaceExerciseId = "bench",
        )

        assert(state.selectedExerciseId == null)
        assert(!state.confirmEnabled)
        assert(state.existingExercises.single().id == "squat")
        assert(!state.existingExercises.single().selectable)
    }

    private val curl = ExerciseDefinition(
        "curl",
        "Curl",
        BodyPart.UpperArms,
        Equipment.Dumbbell,
        Mechanic.Isolation,
    )
    private val machineCurl = ExerciseDefinition(
        "curl-machine",
        "Curl Machine",
        BodyPart.UpperArms,
        Equipment.Machine,
        Mechanic.Isolation,
    )
    private val bench = ExerciseDefinition(
        "bench",
        "Bench",
        BodyPart.Chest,
        Equipment.Barbell,
        Mechanic.Compound,
    )
    private val squat = ExerciseDefinition(
        "squat",
        "Squat",
        BodyPart.UpperLegs,
        Equipment.Barbell,
        Mechanic.Compound,
    )
}
