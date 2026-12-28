package dev.sanastasov.bybon.workout.ui.library

import dev.sanastasov.bybon.ui.stateInWhileInForeground
import dev.sanastasov.bybon.workout.domain.ExerciseQuery
import dev.sanastasov.bybon.workout.domain.ExerciseSort
import dev.sanastasov.bybon.workout.domain.WorkoutsRepository
import dev.sanastasov.bybon.workout.domain.toExerciseQueryOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

class ExerciseLibraryViewModel(
    private val existingExerciseIds: List<String>,
    private val repository: WorkoutsRepository,
    private val coroutineScope: CoroutineScope,
    private val picker: Boolean = true,
    private val replaceExerciseId: String? = null,
) {

    private val _effects = Channel<ExerciseLibraryEffect>(Channel.BUFFERED)
    val effects: Flow<ExerciseLibraryEffect> = _effects.receiveAsFlow()

    private val selectedExerciseId = MutableStateFlow<String?>(null)
    private val filters = MutableStateFlow(ExerciseLibraryFilters())
    private val search = MutableStateFlow<ExerciseLibrarySearch>(ExerciseLibrarySearch.Closed)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val listedExercises = search.flatMapLatest { current ->
        repository.exercises(
            sort = ExerciseSort.TimesPerformed,
            query = current.query,
        ).map { exercises -> exercises to current }
    }

    val uiState: StateFlow<ExerciseLibraryUiState> = combine(
        listedExercises,
        selectedExerciseId,
        filters,
    ) { (exercises, currentSearch), selectedId, currentFilters ->
        exercises.toLibraryUiState(
            selectedExerciseId = selectedId,
            filters = currentFilters,
            existingExerciseIds = existingExerciseIds,
            picker = picker,
            search = currentSearch,
            replaceExerciseId = replaceExerciseId,
        )
    }.stateInWhileInForeground(coroutineScope, ExerciseLibraryUiState())

    fun onAction(action: ExerciseLibraryAction) {
        when (action) {
            is ExerciseLibraryAction.OnToggleExercise -> {
                if (!picker || uiState.value.isExisting(action.exerciseId)) return
                selectedExerciseId.update { current ->
                    if (current == action.exerciseId) null else action.exerciseId
                }
            }

            is ExerciseLibraryAction.OnAddExercise -> {
                check(picker) { "Exercise library is browse-only" }
                check(action.exerciseId !in existingExerciseIds) {
                    "Exercise ${action.exerciseId} is already added"
                }
                check(action.exerciseId != replaceExerciseId) {
                    "Exercise ${action.exerciseId} is already added"
                }
                _effects.trySend(ExerciseLibraryEffect.ExercisePicked(action.exerciseId))
            }

            is ExerciseLibraryAction.OnToggleFilter ->
                filters.update { it.toggle(action.id) }

            is ExerciseLibraryAction.OnOpenExerciseDetails ->
                _effects.trySend(ExerciseLibraryEffect.OpenExerciseDetails(action.exerciseId))

            is ExerciseLibraryAction.OnOpenSearch ->
                search.update { current ->
                    when (current) {
                        is ExerciseLibrarySearch.Open -> current
                        ExerciseLibrarySearch.Closed -> ExerciseLibrarySearch.Open("")
                    }
                }

            is ExerciseLibraryAction.OnCloseSearch ->
                search.value = ExerciseLibrarySearch.Closed

            is ExerciseLibraryAction.OnSearchQueryChanged ->
                search.value = ExerciseLibrarySearch.Open(action.query)
        }
    }
}

private val ExerciseLibrarySearch.query: ExerciseQuery?
    get() = when (this) {
        ExerciseLibrarySearch.Closed -> null
        is ExerciseLibrarySearch.Open -> this.query.toExerciseQueryOrNull()
    }
