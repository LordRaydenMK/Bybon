package dev.sanastasov.bybon.workout.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import dev.sanastasov.bybon.ui.components.BybonTopAppBar
import dev.sanastasov.bybon.ui.defaultScope
import dev.sanastasov.bybon.workout.WorkoutModule
import dev.sanastasov.bybon.workout.domain.Weight

@Composable
fun WorkoutModule.ExerciseHistoryScreen(exerciseId: String, onNavigateBack: () -> Unit) {
    val viewModel = retain {
        ExerciseHistoryViewModel(exerciseId, workoutsRepository, it.defaultScope())
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ExerciseHistoryContent(uiState, onNavigateBack)
}

@Composable
internal fun ExerciseHistoryContent(
    uiState: ExerciseHistoryUiState,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = when (uiState) {
        is ExerciseHistoryUiState.Content -> uiState.name
        ExerciseHistoryUiState.Loading -> "Exercise"
    }
    Scaffold(
        modifier.fillMaxSize(),
        topBar = { BybonTopAppBar(title, onNavigateBack) },
    ) { contentPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            when (uiState) {
                ExerciseHistoryUiState.Loading -> LoadingIndicator()
                is ExerciseHistoryUiState.Content -> HistoryList(uiState)
            }
        }
    }
}

@Composable
private fun LoadingIndicator() {
    Box(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun HistoryList(state: ExerciseHistoryUiState.Content) {
    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (state.sessions.isEmpty()) {
            item(key = "empty-history") {
                Text(
                    EMPTY_EXERCISE_HISTORY_MESSAGE,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        } else {
            itemsIndexed(
                state.sessions,
                key = { index, session -> "$index-${session.dateLabel}-${session.planName}" },
            ) { _, session ->
                RecentSessionBlock(session)
            }
        }
    }
}

@Preview
@Composable
private fun ExerciseHistoryContentPreview() {
    Surface {
        ExerciseHistoryContent(
            ExerciseHistoryUiState.Content(
                name = "Barbell Bench Press",
                sessions = listOf(
                    ExerciseDetailsSessionUi(
                        dateLabel = "20 Sep 2026",
                        planName = "Full Body A",
                        sets = listOf(
                            ExerciseDetailsSetUi(1, "60", 8, Weight.kilograms(75f)),
                            ExerciseDetailsSetUi(2, "60", 7, Weight.kilograms(72f)),
                        ),
                    ),
                    ExerciseDetailsSessionUi(
                        dateLabel = "2 Aug 2026",
                        planName = "Full Body B",
                        sets = listOf(
                            ExerciseDetailsSetUi(1, "58", 8, Weight.kilograms(74f)),
                        ),
                    ),
                ),
            ),
            {},
        )
    }
}
