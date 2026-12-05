package dev.sanastasov.bybon.workout.ui.details

import dev.sanastasov.bybon.domain.toDisplayDate
import dev.sanastasov.bybon.domain.toDisplayDateDotRelative
import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.ExerciseHistoryWindow
import dev.sanastasov.bybon.workout.domain.ExerciseImages
import dev.sanastasov.bybon.workout.domain.ExercisePerformance
import dev.sanastasov.bybon.workout.domain.ExerciseSessionLog
import dev.sanastasov.bybon.workout.domain.ExerciseSet
import dev.sanastasov.bybon.workout.domain.OneRmChange
import dev.sanastasov.bybon.workout.domain.PersonalRecord
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.label
import dev.sanastasov.bybon.workout.domain.toCatalogLabel
import dev.sanastasov.bybon.workout.ui.formatLoadedSet
import dev.sanastasov.bybon.workout.ui.loggedLoadLabel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed class ExerciseDetailsUiState {
    data object Loading : ExerciseDetailsUiState()
    data class Content(
        val name: String,
        val images: ExerciseImages? = null,
        val facts: List<String> = emptyList(),
        val personalRecord: PersonalRecordUi? = null,
        val historyWindow: ExerciseHistoryWindow = ExerciseHistoryWindow.LastTwelveSessions,
        val oneRmTrend: List<ExerciseOneRmPointUi> = emptyList(),
        val recentSessions: List<ExerciseDetailsSessionUi> = emptyList(),
        val primaryMuscles: List<String> = emptyList(),
        val secondaryMuscles: List<String> = emptyList(),
        val description: String? = null,
        val instructions: List<String> = emptyList(),
        val tips: List<String> = emptyList(),
        val tags: List<String> = emptyList(),
    ) : ExerciseDetailsUiState()
}

data class PersonalRecordUi(
    val oneRm: Weight,
    val dateLabel: String,
    val weightKg: String,
    val reps: Int,
)

data class ExerciseOneRmPointUi(
    val dateLabel: String,
    val kilograms: Float,
    val oneRm: Weight,
    val weightKg: String,
    val reps: Int,
    val averageOneRm: Weight? = null,
)

data class PersonalRecordHighlight(
    val oneRm: Weight,
    val weightKg: String,
    val reps: Int,
) {
    fun label(): String = "PR ${oneRm.kilograms} kg · ${formatLoadedSet(weightKg, reps)}"
}

data class ExerciseDetailsSessionUi(
    val dateLabel: String,
    val planName: String,
    val sets: List<ExerciseDetailsSetUi>,
)

data class ExerciseDetailsSetUi(
    val number: Int,
    val weightKg: String,
    val reps: Int,
    val oneRm: Weight?,
    val oneRmChange: OneRmChange? = null,
)

internal fun ExerciseDefinition.toDetailsUi(
    performance: ExercisePerformance = ExercisePerformance(
        personalRecord = null,
        recentSessions = emptyList(),
        historyWindow = ExerciseHistoryWindow.LastTwelveSessions,
    ),
    now: LocalDateTime = LocalDateTime.now(),
): ExerciseDetailsUiState.Content = ExerciseDetailsUiState.Content(
    name = name,
    images = images,
    facts = listOfNotNull(
        bodyPart?.label,
        equipment?.label,
        mechanic?.name,
        forceType?.name,
        difficulty?.name,
    ),
    personalRecord = performance.personalRecord?.toPersonalRecordUi(now.toLocalDate()),
    historyWindow = performance.historyWindow,
    oneRmTrend = performance.recentSessions.toOneRmTrend(),
    recentSessions = performance.recentSessions.map { it.toSessionUi() },
    primaryMuscles = primaryMuscles.map { it.toCatalogLabel() },
    secondaryMuscles = secondaryMuscles.map { it.toCatalogLabel() },
    description = description,
    instructions = instructions.orEmpty(),
    tips = tips.orEmpty(),
    tags = tags.map { it.toCatalogLabel() },
)

private val CHART_DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM", Locale.US)

internal fun PersonalRecord.toPersonalRecordUi(today: LocalDate? = null): PersonalRecordUi {
    val date = achievedAt.toLocalDate()
    return PersonalRecordUi(
        oneRm = oneRm,
        dateLabel = if (today == null) {
            date.toDisplayDate()
        } else {
            date.toDisplayDateDotRelative(today)
        },
        weightKg = set.loggedLoadLabel(),
        reps = set.reps,
    )
}

internal fun List<ExerciseSessionLog>.toOneRmTrend(): List<ExerciseOneRmPointUi> =
    asReversed().mapNotNull { session ->
        val oneRm = session.topSetOneRm ?: return@mapNotNull null
        val averageOneRm = session.averageWorkSetOneRm
        ExerciseOneRmPointUi(
            dateLabel = CHART_DATE_FORMAT.format(session.startedAt),
            kilograms = oneRm.kilogramsValue,
            oneRm = oneRm,
            weightKg = session.topSet.loggedLoadLabel(),
            reps = session.topSet.reps,
            averageOneRm = averageOneRm,
        )
    }

internal fun ExerciseHistoryWindow.label(): String = when (this) {
    ExerciseHistoryWindow.LastThreeMonths -> "Last 3 months"
    ExerciseHistoryWindow.LastTwelveSessions -> "Last 12 sessions"
}

internal fun ExerciseHistoryWindow.emptyHistoryMessage(): String = when (this) {
    ExerciseHistoryWindow.LastThreeMonths -> "No working sets in the last 3 months."
    ExerciseHistoryWindow.LastTwelveSessions -> "No working sets in the last 12 sessions."
}

internal fun oneRmTrendPopupText(points: List<ExerciseOneRmPointUi>, index: Int): String {
    val point = points.getOrNull(index) ?: return ""
    val load = "${point.dateLabel}  ${formatLoadedSet(point.weightKg, point.reps)}"
    val estimated = " · ${point.oneRm.kilograms} kg"
    val average = point.averageOneRm
        ?.takeIf { it != point.oneRm }
        ?.let { " · avg ${it.kilograms} kg" }
        .orEmpty()
    return load + estimated + average
}

private fun ExerciseSessionLog.toSessionUi(): ExerciseDetailsSessionUi = ExerciseDetailsSessionUi(
    dateLabel = startedAt.toLocalDate().toDisplayDate(),
    planName = planName,
    sets = workSets.mapIndexed { index, set ->
        set.toSetUi(index + 1, workSetChanges.getOrNull(index))
    },
)

private fun ExerciseSet.toSetUi(number: Int, oneRmChange: OneRmChange?): ExerciseDetailsSetUi =
    ExerciseDetailsSetUi(
        number = number,
        weightKg = loggedLoadLabel(),
        reps = reps,
        oneRm = oneRm,
        oneRmChange = oneRmChange,
    )
