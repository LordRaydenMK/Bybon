package dev.sanastasov.bybon.workout.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal fun LazyListScope.replacingExerciseItems(
    state: ExerciseLibraryUiState,
    onAction: (ExerciseLibraryAction) -> Unit,
) {
    val header = state.replacingHeader ?: return
    val exercise = state.replacingExercise ?: return
    item(key = "header-replacing") {
        Text(
            header,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
        )
    }
    item(key = "replacing-${exercise.id}") {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        ) {
            ExerciseLibraryCard(exercise, onAction)
        }
    }
}

internal fun LazyListScope.existingExerciseItems(
    state: ExerciseLibraryUiState,
    onAction: (ExerciseLibraryAction) -> Unit,
) {
    val header = state.existingHeader ?: return
    item(key = "header-existing") {
        Text(
            header,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
        )
    }
    items(state.existingExercises, key = { "existing-${it.id}" }) { exercise ->
        val colors = if (exercise.selectable) {
            CardDefaults.cardColors()
        } else {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
        }
        Card(
            Modifier.fillMaxWidth(),
            colors = colors,
        ) {
            ExerciseLibraryCard(exercise, onAction)
        }
    }
}
