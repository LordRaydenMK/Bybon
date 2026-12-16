package dev.sanastasov.bybon.workout.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sanastasov.bybon.ui.components.NumberInputField
import dev.sanastasov.bybon.ui.components.NumberInputRepsMinWidth
import dev.sanastasov.bybon.ui.components.NumberInputWeightMinWidth
import dev.sanastasov.bybon.workout.domain.LoadSign
import dev.sanastasov.bybon.workout.domain.NumberedSet
import dev.sanastasov.bybon.workout.domain.WorkoutExercise
import dev.sanastasov.bybon.workout.domain.usesBodyWeightLoad
import kotlin.time.Duration

@Composable
internal fun SetValuesRow(
    numbered: NumberedSet,
    onBadgeClick: (() -> Unit)?,
    onResetSet: () -> Unit,
    weight: @Composable () -> Unit,
    reps: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    color: Color = Color.Unspecified,
    oneRmColor: Color = Color.Unspecified,
    badgeColor: Color = Color.Unspecified,
    badgeFontWeight: FontWeight? = null,
    valueFontWeight: FontWeight? = null,
) {
    val oneRm = if (numbered.isWarmup) {
        null
    } else {
        numbered.set.oneRm.toOneRmColumnLabel()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SetBadgeColumn(numbered, onBadgeClick, badgeColor, badgeFontWeight)
        PreviousColumn(numbered, onResetSet)
        Box(Modifier.width(ExerciseCardWeightColWidth), contentAlignment = Alignment.Center) {
            weight()
        }
        Text(
            "x",
            Modifier.width(ExerciseCardXColWidth),
            color = color,
            fontWeight = valueFontWeight,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
        )
        Box(Modifier.width(ExerciseCardRepsColWidth), contentAlignment = Alignment.Center) {
            reps()
        }
        Column(
            Modifier.width(ExerciseCardOneRmColWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                oneRm.orEmpty(),
                color = oneRmColor.ifUnspecified(color),
                fontWeight = valueFontWeight,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            if (oneRm != null) {
                SecondarySetLabel(
                    numbered.oneRmDeltaLabel,
                    color = oneRmColor.ifUnspecified(MaterialTheme.colorScheme.onSurfaceVariant),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.width(ExerciseCardTrailingColWidth),
            contentAlignment = Alignment.Center,
        ) {
            trailing()
        }
    }
}

@Composable
private fun SetBadgeColumn(
    numbered: NumberedSet,
    onBadgeClick: (() -> Unit)?,
    badgeColor: Color,
    badgeFontWeight: FontWeight?,
) {
    Box(Modifier.width(ExerciseCardSetColWidth), contentAlignment = Alignment.Center) {
        SetNumberBadge(
            isWarmup = numbered.isWarmup,
            workSetNumber = numbered.workSetNumber,
            onClick = onBadgeClick,
            color = badgeColor,
            fontWeight = badgeFontWeight,
        )
    }
}

@Composable
private fun PreviousColumn(numbered: NumberedSet, onResetSet: () -> Unit) {
    val previous = numbered.set.previous
    Column(
        Modifier
            .width(ExerciseCardPreviousColWidth)
            .then(
                if (previous != null) {
                    Modifier
                        .clickable(onClick = onResetSet)
                        .clearAndSetSemantics {
                            contentDescription = "Reset set to previous session"
                        }
                } else {
                    Modifier
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            previous?.let {
                val usesBodyWeight = numbered.set.exerciseDefinition.equipment.usesBodyWeightLoad
                val load = it.weight?.toLoadLabel(it.loadSign)
                    ?: if (usesBodyWeight) "0" else MISSING_LOAD_LABEL
                "$load x ${it.reps}"
            }.orEmpty(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!numbered.isWarmup && previous != null) {
            SecondarySetLabel(
                numbered.set.previousOneRm.toOneRmColumnLabel(),
            )
        }
    }
}

@Composable
private fun SecondarySetLabel(
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private fun Color.ifUnspecified(fallback: Color): Color =
    if (this == Color.Unspecified) fallback else this

@Composable
internal fun RestOrSpacer(rest: Duration?) {
    if (rest != null) {
        RestTimerRow(rest, Modifier.width(ExerciseCardTrailingColWidth))
    } else {
        Spacer(Modifier.width(ExerciseCardTrailingColWidth))
    }
}

@Composable
internal fun EditableWeight(
    exercise: WorkoutExercise,
    numbered: NumberedSet,
    onEvent: (ExerciseCardEvent) -> Unit,
) {
    val usesBodyWeight = exercise.exerciseDefinition.equipment.usesBodyWeightLoad
    val showMinus = usesBodyWeight && numbered.set.loadSign == LoadSign.Assistance
    val field = @Composable {
        WeightField(exercise, numbered) { weight ->
            onEvent(
                ExerciseCardEvent.OnWeightUpdated(weight, numbered.index, numbered.isWarmup),
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showMinus) {
            Text(
                "-",
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
            )
        }
        if (usesBodyWeight) {
            SignedDecimalInput(field)
        } else {
            field()
        }
    }
}

@Composable
internal fun EditableReps(
    exercise: WorkoutExercise,
    numbered: NumberedSet,
    onEvent: (ExerciseCardEvent) -> Unit,
) {
    RepsField(exercise, numbered) { reps ->
        onEvent(
            ExerciseCardEvent.OnRepsUpdated(reps, numbered.index, numbered.isWarmup),
        )
    }
}

@Composable
internal fun ColumnValue(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        textAlign = TextAlign.Center,
        maxLines = 1,
    )
}

@Composable
private fun WeightField(
    exercise: WorkoutExercise,
    numbered: NumberedSet,
    onWeightChanged: (String) -> Unit,
) {
    val slot = if (numbered.isWarmup) "w" else "s"
    NumberInputField(
        key = "${exercise.id}-$slot${numbered.index}-weight",
        initialText = numbered.set.weight?.kilograms.orEmpty(),
        minWidth = NumberInputWeightMinWidth,
        onTextChanged = onWeightChanged,
        contentDescription = numbered.weightFieldContentDescription,
    )
}

@Composable
private fun RepsField(
    exercise: WorkoutExercise,
    numbered: NumberedSet,
    onRepsChanged: (String) -> Unit,
) {
    val slot = if (numbered.isWarmup) "w" else "s"
    NumberInputField(
        key = "${exercise.id}-$slot${numbered.index}-reps",
        initialText = numbered.set.reps.toString(),
        minWidth = NumberInputRepsMinWidth,
        onTextChanged = onRepsChanged,
        contentDescription = numbered.repsFieldContentDescription,
    )
}
