package dev.sanastasov.bybon.workout.ui.library

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.marcellogalhardo.retained.compose.retain
import dev.sanastasov.bybon.ui.collectEffectWithLifecycle
import dev.sanastasov.bybon.ui.defaultScope
import dev.sanastasov.bybon.ui.icons.icon
import dev.sanastasov.bybon.workout.WorkoutModule
import dev.sanastasov.bybon.workout.domain.BodyPart
import dev.sanastasov.bybon.workout.domain.Equipment
import dev.sanastasov.bybon.workout.domain.catalogExercises
import dev.sanastasov.bybon.workout.domain.fullBodyA
import dev.sanastasov.bybon.workout.domain.label

@Composable
fun WorkoutModule.ExerciseLibraryScreen(
    existingExerciseIds: List<String>,
    picker: Boolean,
    onExercisePicked: (String) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToExerciseDetails: (String) -> Unit,
) {
    val viewModel = retain {
        ExerciseLibraryViewModel(
            existingExerciseIds,
            workoutsRepository,
            it.defaultScope(),
            picker,
        )
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    viewModel.effects.collectEffectWithLifecycle { effect ->
        when (effect) {
            is ExerciseLibraryEffect.ExercisePicked -> onExercisePicked(effect.exerciseId)

            is ExerciseLibraryEffect.OpenExerciseDetails ->
                onNavigateToExerciseDetails(effect.exerciseId)
        }
    }
    ExerciseLibraryContent(uiState, viewModel::onAction, onNavigateBack)
}

@Composable
internal fun ExerciseLibraryContent(
    state: ExerciseLibraryUiState,
    onAction: (ExerciseLibraryAction) -> Unit,
    onNavigateBack: () -> Unit,
) {
    Scaffold(
        Modifier.fillMaxSize(),
        topBar = { ExerciseLibraryTopBar(state, onAction, onNavigateBack) },
        bottomBar = {
            if (state.picker) {
                AddExerciseBar(state.addEnabled) {
                    state.selectedExerciseId?.let {
                        onAction(ExerciseLibraryAction.OnAddExercise(it))
                    }
                }
            }
        },
    ) { contentPadding ->
        Column(
            Modifier
                .padding(contentPadding)
                .fillMaxSize(),
        ) {
            FilterChipRows(state, onAction)
            LazyColumn(
                Modifier
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                exerciseLibraryItems(state, onAction)
            }
        }
    }
}

@Composable
private fun FilterChipRows(
    state: ExerciseLibraryUiState,
    onAction: (ExerciseLibraryAction) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChipRow(
            chips = state.bodyPartChips,
            showClear = state.showClearBodyParts,
            clear = ExerciseLibraryFilterId.ClearBodyParts,
            clearDescription = "Clear muscle groups",
            onAction = onAction,
        )
        FilterChipRow(
            chips = state.equipmentChips,
            showClear = state.showClearEquipment,
            clear = ExerciseLibraryFilterId.ClearEquipment,
            clearDescription = "Clear equipment",
            onAction = onAction,
        )
    }
}

@Composable
private fun FilterChipRow(
    chips: List<ExerciseLibraryFilterChipUi>,
    showClear: Boolean,
    clear: ExerciseLibraryFilterId,
    clearDescription: String,
    onAction: (ExerciseLibraryAction) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showClear) {
            IconButton(
                onClick = { onAction(ExerciseLibraryAction.OnToggleFilter(clear)) },
            ) {
                Icon(Icons.Filled.Close, clearDescription)
            }
        }
        Row(
            Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            chips.forEach { chip ->
                key(chip.id) {
                    FilterChip(
                        selected = chip.selected,
                        onClick = { onAction(ExerciseLibraryAction.OnToggleFilter(chip.id)) },
                        label = { Text(chip.label) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AddExerciseBar(enabled: Boolean, onClick: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Button(
            onClick,
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            enabled = enabled,
        ) {
            Text("Add exercise")
        }
    }
}

private fun LazyListScope.exerciseLibraryItems(
    state: ExerciseLibraryUiState,
    onAction: (ExerciseLibraryAction) -> Unit,
) {
    state.existingHeader?.let { header ->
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
    if (state.showEmptyState) {
        item(key = "empty-filter") {
            Text(
                "No matching exercises",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
    } else {
        state.groups.forEach { group ->
            item(key = "header-${group.bodyPart}") {
                BodyPartHeader(group.bodyPart)
            }
            items(group.exercises, key = { it.id }) { exercise ->
                Card(Modifier.fillMaxWidth()) {
                    ExerciseLibraryCard(exercise, onAction)
                }
            }
        }
    }
}

@Composable
private fun BodyPartHeader(bodyPart: BodyPart) {
    Text(
        bodyPart.label,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
private fun ExerciseLibraryCard(
    exercise: ExerciseLibraryItemUi,
    onAction: (ExerciseLibraryAction) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier
                .weight(1f)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Open exercise details",
                    onClick = {
                        onAction(ExerciseLibraryAction.OnOpenExerciseDetails(exercise.id))
                    },
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExerciseArtwork(exercise)
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    exercise.name,
                    fontWeight = FontWeight.Bold,
                )
                exercise.equipmentLabel?.let { label ->
                    Text(
                        label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (exercise.selectable) {
            Checkbox(
                exercise.selected,
                { onAction(ExerciseLibraryAction.OnToggleExercise(exercise.id)) },
                Modifier.clearAndSetSemantics {
                    contentDescription = if (exercise.selected) {
                        "Deselect ${exercise.name}"
                    } else {
                        "Select ${exercise.name}"
                    }
                },
            )
        }
    }
}

private val EquipmentIconSize = 40.dp

@Composable
private fun ExerciseArtwork(exercise: ExerciseLibraryItemUi) {
    val equipment = exercise.equipment
    val imageUrl = exercise.imageUrl
    val fallback = equipment?.let { rememberVectorPainter(it.icon) }
    if (imageUrl == null && equipment == null) return
    Box(
        Modifier
            .size(EquipmentIconSize)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl != null) {
            AsyncImage(
                imageUrl.toString(),
                contentDescription = null,
                Modifier.size(EquipmentIconSize),
                placeholder = fallback,
                error = fallback,
                contentScale = ContentScale.Crop,
            )
        } else if (equipment != null) {
            Icon(
                equipment.icon,
                contentDescription = null,
                Modifier
                    .size(EquipmentIconSize)
                    .padding(8.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview
@Composable
private fun ExerciseLibraryContentPreview() {
    val backDispatcher = remember { PreviewOnBackPressedDispatcherOwner() }
    CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides backDispatcher) {
        Surface {
            ExerciseLibraryContent(
                catalogExercises.toLibraryUiState(
                    selectedExerciseId = "incline-db-curl",
                    existingExerciseIds = fullBodyA.sets.map { it.exercise.id },
                ),
                {},
                {},
            )
        }
    }
}

@Preview
@Composable
private fun ExerciseLibraryEmptyFilterPreview() {
    val backDispatcher = remember { PreviewOnBackPressedDispatcherOwner() }
    CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides backDispatcher) {
        Surface {
            ExerciseLibraryContent(
                catalogExercises.toLibraryUiState(
                    filters = ExerciseLibraryFilters(
                        bodyParts = setOf(BodyPart.LowerArms),
                        equipment = setOf(Equipment.AssistedBodyWeight),
                    ),
                ),
                {},
                {},
            )
        }
    }
}

private class PreviewOnBackPressedDispatcherOwner : OnBackPressedDispatcherOwner {
    override val lifecycle: Lifecycle = LifecycleRegistry(this).also { registry ->
        registry.currentState = Lifecycle.State.RESUMED
    }
    override val onBackPressedDispatcher: OnBackPressedDispatcher = OnBackPressedDispatcher()
}
