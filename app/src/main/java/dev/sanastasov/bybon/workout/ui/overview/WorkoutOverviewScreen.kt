package dev.sanastasov.bybon.workout.ui.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.ResultEffect
import dev.marcellogalhardo.retained.compose.retain
import dev.sanastasov.bybon.ui.ClearFocusOnImeHidden
import dev.sanastasov.bybon.ui.collectEffectWithLifecycle
import dev.sanastasov.bybon.ui.components.BybonTopAppBar
import dev.sanastasov.bybon.ui.defaultScope
import dev.sanastasov.bybon.workout.WorkoutModule
import dev.sanastasov.bybon.workout.domain.PreviousSetPerformance
import dev.sanastasov.bybon.workout.domain.SetState
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.WorkoutExercise
import dev.sanastasov.bybon.workout.domain.WorkoutPlanId
import dev.sanastasov.bybon.workout.domain.fullBodyA
import dev.sanastasov.bybon.workout.domain.toLoggedLoad
import dev.sanastasov.bybon.workout.domain.toOverviewSession
import dev.sanastasov.bybon.workout.ui.ExerciseCard
import dev.sanastasov.bybon.workout.ui.ExerciseCardEvent
import dev.sanastasov.bybon.workout.ui.ExerciseCardMode
import dev.sanastasov.bybon.workout.ui.ExerciseOverflow
import dev.sanastasov.bybon.workout.ui.library.EXERCISE_LIBRARY_RESULT_KEY
import dev.sanastasov.bybon.workout.ui.library.ExerciseLibraryResult
import dev.sanastasov.bybon.workout.ui.session.StartMode
import java.time.LocalDateTime
import kotlin.time.Duration

@Composable
fun WorkoutModule.WorkoutOverviewScreen(
    planId: WorkoutPlanId,
    onBack: () -> Unit,
    onStartSession: (StartMode) -> Unit,
    onNavigateToExerciseLibrary: (List<String>, String?) -> Unit,
    onNavigateToExerciseDetails: (String) -> Unit,
) {
    val viewModel = retain {
        WorkoutOverviewViewModel(planId, workoutsRepository, it.defaultScope())
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val resultBus = LocalResultEventBus.current
    ResultEffect<ExerciseLibraryResult>(resultKey = EXERCISE_LIBRARY_RESULT_KEY) { result ->
        resultBus.removeResult(resultKey = EXERCISE_LIBRARY_RESULT_KEY)
        viewModel.onAction(
            WorkoutOverviewAction.OnExercisePicked(result.exerciseId, result.replaceExerciseId),
        )
    }
    viewModel.effects.collectEffectWithLifecycle { effect ->
        when (effect) {
            is WorkoutOverviewEffect.NavigateToSession -> onStartSession(effect.start)

            WorkoutOverviewEffect.NavigateBack -> onBack()

            is WorkoutOverviewEffect.OpenExerciseLibrary ->
                onNavigateToExerciseLibrary(effect.existingExerciseIds, effect.replaceExerciseId)

            is WorkoutOverviewEffect.OpenExerciseDetails ->
                onNavigateToExerciseDetails(effect.exerciseId)
        }
    }
    uiState?.let {
        OverviewScreenContent(it, viewModel::onAction, onBack)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OverviewScreenContent(
    state: WorkoutOverviewUiState,
    onAction: (WorkoutOverviewAction) -> Unit,
    onBack: () -> Unit,
) {
    val session = state.session
    val imeVisible = WindowInsets.isImeVisible
    ClearFocusOnImeHidden()
    Scaffold(
        topBar = { OverviewTopBar(state, onBack, onAction) },
    ) { contentPadding ->
        Column(
            Modifier
                .padding(contentPadding)
                .consumeWindowInsets(contentPadding)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .fillMaxSize(),
        ) {
            OverviewHeader(state, onAction)

            Spacer(Modifier.height(16.dp))

            LazyColumn(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                itemsIndexed(
                    session.exercises,
                    key = { _, exercise -> exercise.id },
                ) { index, exercise ->
                    OverviewExerciseCard(
                        exercise,
                        session.exerciseOverflow(index, onAction),
                        canRemoveExercise = session.exercises.size > 1,
                        onAction,
                    )
                }
                item(key = "add-exercise") {
                    OutlinedButton(
                        { onAction(WorkoutOverviewAction.OnAddExercise) },
                        Modifier.fillMaxWidth(),
                    ) {
                        Text("Add Exercise")
                    }
                }
            }

            if (!imeVisible) {
                Spacer(Modifier.height(16.dp))
                OverviewActions(onAction)
            }
        }
    }
}

@Composable
private fun OverviewActions(onAction: (WorkoutOverviewAction) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedButton(
            { onAction(WorkoutOverviewAction.OnSaveDraft) },
        ) {
            Text("Save")
        }
        Button(
            { onAction(WorkoutOverviewAction.OnStartWorkout) },
            Modifier.weight(1f),
        ) {
            Text("Start Workout")
        }
    }
}

@Composable
private fun OverviewTopBar(
    state: WorkoutOverviewUiState,
    onBack: () -> Unit,
    onAction: (WorkoutOverviewAction) -> Unit,
) {
    val planName = state.session.planName
    BybonTopAppBar(
        planName,
        onBack,
        actions = {
            if (state.canDiscardDraft) {
                OverviewOverflowMenu(planName) {
                    onAction(WorkoutOverviewAction.OnDiscardDraft)
                }
            }
        },
    )
}

@Composable
private fun OverviewOverflowMenu(planName: String, onDiscardDraft: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton({ expanded = true }) {
            Icon(
                Icons.Filled.MoreVert,
                contentDescription = "More options for $planName",
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text("Discard Draft") },
                onClick = {
                    expanded = false
                    onDiscardDraft()
                },
            )
        }
    }
}

@Composable
private fun OverviewHeader(
    state: WorkoutOverviewUiState,
    onAction: (WorkoutOverviewAction) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(state.session.planName, fontWeight = FontWeight.Bold)
            state.session.note?.let {
                Spacer(Modifier.height(4.dp))
                Text(it)
            }
            state.previousDate?.let {
                Spacer(Modifier.height(4.dp))
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        AdjustButtons(
            onDecrease = { onAction(WorkoutOverviewAction.OnDecreaseWorkout) },
            onIncrease = { onAction(WorkoutOverviewAction.OnIncreaseWorkout) },
            decreaseContentDescription = "Decrease weight and reps for all exercises",
            increaseContentDescription = "Increase weight and reps for all exercises",
        )
    }
}

@Composable
private fun LazyItemScope.OverviewExerciseCard(
    exercise: WorkoutExercise,
    overflow: ExerciseOverflow?,
    canRemoveExercise: Boolean,
    onAction: (WorkoutOverviewAction) -> Unit,
) {
    Card(
        Modifier
            .fillMaxWidth()
            .animateItem(),
    ) {
        ExerciseCard(
            exercise = exercise,
            mode = ExerciseCardMode.Overview,
            onEvent = { event -> onAction(event.toOverviewAction(exercise)) },
            overflow = overflow,
            onRemoveExercise = if (canRemoveExercise) {
                { onAction(WorkoutOverviewAction.OnRemoveExercise(exercise)) }
            } else {
                null
            },
            onReplaceExercise = {
                onAction(WorkoutOverviewAction.OnReplaceExercise(exercise))
            },
            onTitleClick = {
                onAction(WorkoutOverviewAction.OnOpenExerciseDetails(exercise.id))
            },
        )
    }
}

private fun ExerciseCardEvent.toOverviewAction(exercise: WorkoutExercise): WorkoutOverviewAction =
    when (this) {
        ExerciseCardEvent.OnIncrease -> WorkoutOverviewAction.OnIncreaseExercise(exercise)

        ExerciseCardEvent.OnDecrease -> WorkoutOverviewAction.OnDecreaseExercise(exercise)

        ExerciseCardEvent.OnResetAllSets -> WorkoutOverviewAction.OnResetExercise(exercise)

        is ExerciseCardEvent.OnResetSet ->
            WorkoutOverviewAction.OnResetSet(exercise, index, isWarmup)

        is ExerciseCardEvent.OnWeightUpdated ->
            WorkoutOverviewAction.OnWeightUpdated(weight, exercise, index, isWarmup)

        is ExerciseCardEvent.OnRepsUpdated ->
            WorkoutOverviewAction.OnRepsUpdated(reps, exercise, index, isWarmup)

        ExerciseCardEvent.OnAddSet -> WorkoutOverviewAction.OnAddSet(exercise)

        ExerciseCardEvent.OnRemoveLastSet -> WorkoutOverviewAction.RemoveLastSet(exercise)

        ExerciseCardEvent.OnRemoveLastWarmupSet ->
            WorkoutOverviewAction.RemoveLastWarmupSet(exercise)

        ExerciseCardEvent.OnConvertToWarmup -> WorkoutOverviewAction.OnConvertToWarmup(exercise)

        ExerciseCardEvent.OnConvertToWorkSet -> WorkoutOverviewAction.OnConvertToWorkSet(exercise)

        ExerciseCardEvent.OnSwitchLoadSign -> WorkoutOverviewAction.OnSwitchLoadSign(exercise)

        is ExerciseCardEvent.OnCompleteSet -> error("Complete set is not supported in overview")
    }

@Composable
private fun AdjustButtons(
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    decreaseContentDescription: String,
    increaseContentDescription: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onDecrease,
            Modifier.semantics { contentDescription = decreaseContentDescription },
        ) {
            Text("−", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall)
        }
        IconButton(
            onIncrease,
            Modifier.semantics { contentDescription = increaseContentDescription },
        ) {
            Text("+", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Preview
@Composable
private fun OverviewScreenContentPreview() {
    val previous = fullBodyA.toOverviewSession().let { session ->
        session.copy(
            exercises = session.exercises.map { exercise ->
                val equipment = exercise.exerciseDefinition.equipment
                val load = Weight.kilograms(45)
                val logged = if (equipment == null) {
                    load.toLoggedLoad()
                } else {
                    load.toLoggedLoad(equipment)
                }
                exercise.copy(
                    sets = exercise.sets.map { set ->
                        set.copy(
                            weight = logged,
                            reps = 9,
                            setState = SetState.Completed(),
                            previous = PreviousSetPerformance(logged, 9),
                        )
                    },
                    warmupSets = exercise.warmupSets?.map { set ->
                        set.copy(setState = SetState.Completed())
                    },
                )
            },
            startedAt = LocalDateTime.of(2026, 1, 1, 12, 0),
            duration = Duration.ZERO,
        )
    }
    val session = fullBodyA.toOverviewSession(previous)
    OverviewScreenContent(
        WorkoutOverviewUiState(
            session.copy(
                exercises = session.exercises.map { exercise ->
                    exercise.copy(
                        sets = exercise.sets.map { set -> set.copy(reps = set.reps + 1) },
                    )
                },
            ),
            previousDate = previousPlanDateLabel(previous.startedAt),
        ),
        {},
        {},
    )
}
