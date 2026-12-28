package dev.sanastasov.bybon.workout.ui.edit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marcellogalhardo.retained.compose.retain
import dev.sanastasov.bybon.ui.ClearFocusOnImeHidden
import dev.sanastasov.bybon.ui.collectEffectWithLifecycle
import dev.sanastasov.bybon.ui.components.BybonTopAppBar
import dev.sanastasov.bybon.ui.defaultScope
import dev.sanastasov.bybon.workout.WorkoutModule
import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.ExerciseSet
import dev.sanastasov.bybon.workout.domain.SetState
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.WorkoutExercise
import dev.sanastasov.bybon.workout.domain.WorkoutSessionId
import dev.sanastasov.bybon.workout.domain.catalogExercise
import dev.sanastasov.bybon.workout.domain.toLoggedLoad
import dev.sanastasov.bybon.workout.ui.ExerciseCard
import dev.sanastasov.bybon.workout.ui.ExerciseCardEvent
import dev.sanastasov.bybon.workout.ui.ExerciseCardMode

@Composable
fun WorkoutModule.EditWorkoutScreen(
    sessionId: WorkoutSessionId,
    exerciseId: String,
    onNavigateBack: () -> Unit,
) {
    val viewModel = retain {
        EditWorkoutViewModel(sessionId, exerciseId, workoutsRepository, it.defaultScope())
    }
    val exercise by viewModel.uiState.collectAsStateWithLifecycle()
    viewModel.effects.collectEffectWithLifecycle { effect ->
        when (effect) {
            EditWorkoutEffect.NavigateBack -> onNavigateBack()
        }
    }
    EditWorkoutContent(exercise, viewModel::onAction, onNavigateBack)
}

@Composable
internal fun EditWorkoutContent(
    exercise: WorkoutExercise?,
    onAction: (EditWorkoutAction) -> Unit,
    onNavigateBack: () -> Unit,
) {
    ClearFocusOnImeHidden()
    Scaffold(
        Modifier.fillMaxSize(),
        topBar = { BybonTopAppBar("Edit workout", onNavigateBack) },
    ) { contentPadding ->
        if (exercise == null) {
            LoadingIndicator(Modifier.padding(contentPadding))
        } else {
            EditWorkoutEditor(exercise, onAction, Modifier.padding(contentPadding))
        }
    }
}

@Composable
private fun LoadingIndicator(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun EditWorkoutEditor(
    exercise: WorkoutExercise,
    onAction: (EditWorkoutAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 24.dp),
    ) {
        Card(Modifier.weight(1f).fillMaxWidth()) {
            ExerciseCard(
                exercise = exercise,
                mode = ExerciseCardMode.Edit,
                onEvent = { event ->
                    event.toEditAction()?.let(onAction)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(16.dp))
        Button(
            { onAction(EditWorkoutAction.OnSave) },
            Modifier.fillMaxWidth(),
        ) {
            Text("Save")
        }
    }
}

private fun ExerciseCardEvent.toEditAction(): EditWorkoutAction? = when (this) {
    ExerciseCardEvent.OnIncrease -> EditWorkoutAction.OnIncrease

    ExerciseCardEvent.OnDecrease -> EditWorkoutAction.OnDecrease

    ExerciseCardEvent.OnResetAllSets -> EditWorkoutAction.OnResetAllSets

    is ExerciseCardEvent.OnResetSet -> EditWorkoutAction.OnResetSet(index, isWarmup)

    is ExerciseCardEvent.OnWeightUpdated ->
        EditWorkoutAction.OnWeightUpdated(weight, index, isWarmup)

    is ExerciseCardEvent.OnRepsUpdated -> EditWorkoutAction.OnRepsUpdated(reps, index, isWarmup)

    ExerciseCardEvent.OnAddSet -> EditWorkoutAction.OnAddSet

    ExerciseCardEvent.OnRemoveLastSet -> EditWorkoutAction.OnRemoveLastSet

    ExerciseCardEvent.OnRemoveLastWarmupSet -> EditWorkoutAction.OnRemoveLastWarmupSet

    ExerciseCardEvent.OnConvertToWarmup -> EditWorkoutAction.OnConvertToWarmup

    ExerciseCardEvent.OnConvertToWorkSet -> EditWorkoutAction.OnConvertToWorkSet

    ExerciseCardEvent.OnSwitchLoadSign -> EditWorkoutAction.OnSwitchLoadSign

    is ExerciseCardEvent.OnCompleteSet -> null
}

@Preview
@Composable
private fun EditWorkoutContentPreview() {
    Surface {
        EditWorkoutContent(previewEditExercise(), onAction = {}, onNavigateBack = {})
    }
}

internal fun previewEditExercise(): WorkoutExercise {
    val definition = catalogExercise("bench-press")
    return WorkoutExercise(
        exerciseDefinition = definition,
        repRange = 6..10,
        warmupSets = listOf(definition.loggedSet(40f, 5), definition.loggedSet(60f, 3)),
        sets = listOf(
            definition.loggedSet(80f, 8),
            definition.loggedSet(80f, 7),
            definition.loggedSet(75f, 6),
        ),
    )
}

private fun ExerciseDefinition.loggedSet(kilograms: Float, reps: Int): ExerciseSet = ExerciseSet(
    exerciseDefinition = this,
    weight = Weight.kilograms(kilograms).toLoggedLoad(),
    reps = reps,
    setState = SetState.Completed(),
)
