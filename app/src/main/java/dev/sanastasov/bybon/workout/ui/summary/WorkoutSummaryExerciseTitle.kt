package dev.sanastasov.bybon.workout.ui.summary

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import dev.sanastasov.bybon.workout.ui.ExerciseOverflowMenu

@Composable
internal fun ExerciseTitleRow(
    exercise: WorkoutSummaryExerciseUi,
    onAction: (WorkoutSummaryAction) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            exercise.name,
            Modifier
                .weight(1f)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Open exercise details",
                    onClick = {
                        onAction(WorkoutSummaryAction.OnOpenExerciseDetails(exercise.id))
                    },
                ),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
        )
        ExerciseOverflowMenu(exercise.name) { dismiss ->
            DropdownMenuItem(
                text = { Text("Edit workout") },
                onClick = {
                    dismiss()
                    onAction(WorkoutSummaryAction.OnEditExercise(exercise.id))
                },
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = "Edit ${exercise.name}"
                },
            )
        }
    }
}
