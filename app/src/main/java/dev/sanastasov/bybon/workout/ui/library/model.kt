package dev.sanastasov.bybon.workout.ui.library

import dev.sanastasov.bybon.workout.domain.BodyPart
import dev.sanastasov.bybon.workout.domain.Equipment
import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.label
import dev.sanastasov.bybon.workout.domain.libraryUrl
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl

const val EXERCISE_LIBRARY_RESULT_KEY = "exercise_id"

private const val ALREADY_ADDED_HEADER = "Already added"
private const val REPLACING_HEADER = "Replacing"
private const val ADD_EXERCISE_LABEL = "Add exercise"
private const val REPLACE_EXERCISE_LABEL = "Replace exercise"

@Serializable
data class ExerciseLibraryResult(
    val exerciseId: String,
    val replaceExerciseId: String? = null,
)

sealed class ExerciseLibrarySearch {
    data object Closed : ExerciseLibrarySearch()

    data class Open(
        val query: String,
    ) : ExerciseLibrarySearch()
}

data class ExerciseLibraryReplacingUi(
    val exerciseId: String,
    val exercise: ExerciseLibraryItemUi,
)

data class ExerciseLibraryUiState(
    val existingExercises: List<ExerciseLibraryItemUi> = emptyList(),
    val groups: List<ExerciseLibraryGroup> = emptyList(),
    val bodyPartChips: List<ExerciseLibraryFilterChipUi> = emptyList(),
    val equipmentChips: List<ExerciseLibraryFilterChipUi> = emptyList(),
    val selectedExerciseId: String? = null,
    val picker: Boolean = true,
    val search: ExerciseLibrarySearch = ExerciseLibrarySearch.Closed,
    val replacing: ExerciseLibraryReplacingUi? = null,
) {
    val confirmEnabled: Boolean
        get() = picker &&
            selectedExerciseId != null &&
            selectedExerciseId != replacing?.exerciseId

    val addEnabled: Boolean get() = confirmEnabled

    val confirmLabel: String
        get() = if (replacing != null) REPLACE_EXERCISE_LABEL else ADD_EXERCISE_LABEL

    val showClearBodyParts: Boolean
        get() = bodyPartChips.any { it.selected }

    val showClearEquipment: Boolean
        get() = equipmentChips.any { it.selected }

    val showEmptyState: Boolean
        get() = groups.isEmpty() &&
            (showClearBodyParts || showClearEquipment || openQuery.isNotBlank())

    private val openQuery: String
        get() = (search as? ExerciseLibrarySearch.Open)?.query.orEmpty()

    val existingHeader: String?
        get() = if (existingExercises.isNotEmpty()) ALREADY_ADDED_HEADER else null

    val replacingHeader: String?
        get() = if (replacing != null) REPLACING_HEADER else null

    fun isExisting(exerciseId: String): Boolean = replacing?.exerciseId == exerciseId ||
        existingExercises.any { it.id == exerciseId && !it.selectable }
}

data class ExerciseLibraryGroup(
    val bodyPart: BodyPart,
    val exercises: List<ExerciseLibraryItemUi>,
)

data class ExerciseLibraryItemUi(
    val id: String,
    val name: String,
    val equipment: Equipment?,
    val imageUrl: HttpUrl? = null,
    val selected: Boolean = false,
    val selectable: Boolean = true,
    val highlighted: Boolean = false,
) {
    val equipmentLabel: String? get() = equipment?.label
}

data class ExerciseLibraryFilterChipUi(
    val id: ExerciseLibraryFilterId,
    val label: String,
    val selected: Boolean,
)

sealed interface ExerciseLibraryFilterId {
    data object ClearBodyParts : ExerciseLibraryFilterId

    data object ClearEquipment : ExerciseLibraryFilterId

    data class BodyPartFilter(
        val bodyPart: BodyPart,
    ) : ExerciseLibraryFilterId

    data class EquipmentFilter(
        val equipment: Equipment,
    ) : ExerciseLibraryFilterId
}

data class ExerciseLibraryFilters(
    val bodyParts: Set<BodyPart> = emptySet(),
    val equipment: Set<Equipment> = emptySet(),
) {
    fun toggle(id: ExerciseLibraryFilterId): ExerciseLibraryFilters = when (id) {
        ExerciseLibraryFilterId.ClearBodyParts -> copy(bodyParts = emptySet())

        ExerciseLibraryFilterId.ClearEquipment -> copy(equipment = emptySet())

        is ExerciseLibraryFilterId.BodyPartFilter -> copy(
            bodyParts = bodyParts.toggle(id.bodyPart),
        )

        is ExerciseLibraryFilterId.EquipmentFilter -> copy(
            equipment = equipment.toggle(id.equipment),
        )
    }
}

sealed class ExerciseLibraryAction {
    data class OnToggleExercise(
        val exerciseId: String,
    ) : ExerciseLibraryAction()

    data class OnAddExercise(
        val exerciseId: String,
    ) : ExerciseLibraryAction()

    data class OnToggleFilter(
        val id: ExerciseLibraryFilterId,
    ) : ExerciseLibraryAction()

    data class OnOpenExerciseDetails(
        val exerciseId: String,
    ) : ExerciseLibraryAction()

    data object OnOpenSearch : ExerciseLibraryAction()

    data object OnCloseSearch : ExerciseLibraryAction()

    data class OnSearchQueryChanged(
        val query: String,
    ) : ExerciseLibraryAction()
}

sealed class ExerciseLibraryEffect {
    data class ExercisePicked(
        val exerciseId: String,
    ) : ExerciseLibraryEffect()

    data class OpenExerciseDetails(
        val exerciseId: String,
    ) : ExerciseLibraryEffect()
}

fun List<ExerciseDefinition>.toLibraryUiState(
    selectedExerciseId: String? = null,
    filters: ExerciseLibraryFilters = ExerciseLibraryFilters(),
    existingExerciseIds: List<String> = emptyList(),
    picker: Boolean = true,
    search: ExerciseLibrarySearch = ExerciseLibrarySearch.Closed,
    replaceExerciseId: String? = null,
): ExerciseLibraryUiState {
    val bodyPartChips = filters.toBodyPartChips()
    val equipmentChips = filters.toEquipmentChips()
    if (!picker) {
        return ExerciseLibraryUiState(
            groups = matching(filters).groupedByBodyPart().map { group ->
                group.copy(exercises = group.exercises.map { it.copy(selectable = false) })
            },
            bodyPartChips = bodyPartChips,
            equipmentChips = equipmentChips,
            picker = false,
            search = search,
        )
    }
    val replacingId = replaceExerciseId
    val alreadyAddedIds = existingExerciseIds.filter { it != replacingId }
    val blockedIds = alreadyAddedIds.toSet() + setOfNotNull(replacingId)
    val pendingId = selectedExerciseId
        .takeUnless { it in blockedIds }
        ?.takeIf { id -> any { it.id == id } }
    val replacing = replacingId?.let { id ->
        firstOrNull { it.id == id }?.let { definition ->
            ExerciseLibraryReplacingUi(
                exerciseId = id,
                exercise = definition.toLibraryItem(
                    selectedExerciseId = null,
                    selectable = false,
                    highlighted = true,
                ),
            )
        }
    }
    val keepSelectionInLibrary = replacing != null
    return ExerciseLibraryUiState(
        existingExercises = alreadyAddedIds.toExistingItems(
            this,
            pendingId = pendingId.takeUnless { keepSelectionInLibrary },
        ),
        groups = matching(filters)
            .filter { it.id !in blockedIds && (keepSelectionInLibrary || it.id != pendingId) }
            .groupedByBodyPart(pendingId),
        bodyPartChips = bodyPartChips,
        equipmentChips = equipmentChips,
        selectedExerciseId = pendingId,
        picker = true,
        search = search,
        replacing = replacing,
    )
}

private fun List<String>.toExistingItems(
    catalog: List<ExerciseDefinition>,
    pendingId: String?,
): List<ExerciseLibraryItemUi> {
    val byId = catalog.associateBy { it.id }
    val items = mapNotNull { id ->
        byId[id]?.toLibraryItem(selectedExerciseId = null, selectable = false)
    }
    val pending = pendingId?.let { id -> byId[id]?.toLibraryItem(id) }
    return if (pending != null) items + pending else items
}

fun List<ExerciseDefinition>.matching(filters: ExerciseLibraryFilters): List<ExerciseDefinition> =
    filter { exercise ->
        val matchesBodyPart =
            filters.bodyParts.isEmpty() || exercise.bodyPart in filters.bodyParts
        val matchesEquipment =
            filters.equipment.isEmpty() || exercise.equipment in filters.equipment
        matchesBodyPart && matchesEquipment
    }

fun List<ExerciseDefinition>.groupedByBodyPart(
    selectedExerciseId: String? = null,
): List<ExerciseLibraryGroup> {
    val byGroup = groupBy { it.bodyPart }
    return BodyPart.entries.mapNotNull { bodyPart ->
        byGroup[bodyPart]?.let { exercises ->
            ExerciseLibraryGroup(
                bodyPart = bodyPart,
                exercises = exercises.map { it.toLibraryItem(selectedExerciseId) },
            )
        }
    }
}

fun ExerciseLibraryFilters.toBodyPartChips(): List<ExerciseLibraryFilterChipUi> =
    BodyPart.entries.map { bodyPart ->
        ExerciseLibraryFilterChipUi(
            id = ExerciseLibraryFilterId.BodyPartFilter(bodyPart),
            label = bodyPart.label,
            selected = bodyPart in bodyParts,
        )
    }

fun ExerciseLibraryFilters.toEquipmentChips(): List<ExerciseLibraryFilterChipUi> =
    Equipment.entries.map { equipment ->
        ExerciseLibraryFilterChipUi(
            id = ExerciseLibraryFilterId.EquipmentFilter(equipment),
            label = equipment.label,
            selected = equipment in this.equipment,
        )
    }

private fun ExerciseDefinition.toLibraryItem(
    selectedExerciseId: String?,
    selectable: Boolean = true,
    highlighted: Boolean = false,
): ExerciseLibraryItemUi = ExerciseLibraryItemUi(
    id = id,
    name = name,
    equipment = equipment,
    imageUrl = images?.libraryUrl,
    selected = selectable && id == selectedExerciseId,
    selectable = selectable,
    highlighted = highlighted,
)

private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item
