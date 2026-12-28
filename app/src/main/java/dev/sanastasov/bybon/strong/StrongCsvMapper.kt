@file:Suppress("TooManyFunctions")

package dev.sanastasov.bybon.strong

import dev.sanastasov.bybon.workout.domain.BodyPart
import dev.sanastasov.bybon.workout.domain.Equipment
import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.ExerciseSet
import dev.sanastasov.bybon.workout.domain.ExerciseSource
import dev.sanastasov.bybon.workout.domain.LoggedLoad
import dev.sanastasov.bybon.workout.domain.Mechanic
import dev.sanastasov.bybon.workout.domain.PlanedExercise
import dev.sanastasov.bybon.workout.domain.SetState
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.WorkoutExercise
import dev.sanastasov.bybon.workout.domain.WorkoutPlan
import dev.sanastasov.bybon.workout.domain.WorkoutPlanId
import dev.sanastasov.bybon.workout.domain.WorkoutSession
import dev.sanastasov.bybon.workout.domain.defaultRest
import dev.sanastasov.bybon.workout.domain.usesBodyWeightLoad
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.max
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val strongDateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

private val planNameFillers = setOf("workout", "session", "training", "routine", "day")

/**
 * Strong display name → catalog id, when the name is that exercise.
 * Mechanic, body part, and equipment are the RepDB values, used when this catalog does not contain the id.
 */
private data class StrongExercise(
    val catalogId: String? = null,
    val mechanic: Mechanic,
    val bodyPart: BodyPart,
    val equipment: Equipment? = null,
    val equipmentSlug: String? = null,
)

private data class NamedEquipment(
    val equipment: Equipment? = null,
    val slug: String? = null,
)

private data class EquipmentToken(
    val needles: List<String>,
    val equipment: Equipment?,
    val slug: String?,
    val matchAll: Boolean = false,
)

private val equipmentTokens = listOf(
    EquipmentToken(listOf("trap bar", "hex bar"), Equipment.Barbell, "trap_bar"),
    EquipmentToken(listOf("ez-bar", "ez bar"), Equipment.Machine, "ez_bar"),
    EquipmentToken(listOf("smith"), Equipment.Machine, "smith_machine"),
    EquipmentToken(listOf("kettlebell"), equipment = null, slug = "kettlebell"),
    EquipmentToken(listOf("dumbbell"), Equipment.Dumbbell, "dumbbell"),
    EquipmentToken(listOf("barbell"), Equipment.Barbell, "barbell"),
    EquipmentToken(listOf("cable"), Equipment.Machine, "cable"),
    EquipmentToken(
        listOf("assisted", "pull"),
        Equipment.AssistedBodyWeight,
        "assisted_pullup_machine",
        matchAll = true,
    ),
    EquipmentToken(
        listOf("assisted", "chin"),
        Equipment.AssistedBodyWeight,
        "assisted_pullup_machine",
        matchAll = true,
    ),
    EquipmentToken(
        listOf("assisted", "dip"),
        Equipment.AssistedBodyWeight,
        "dip_machine",
        matchAll = true,
    ),
    EquipmentToken(listOf("assisted"), Equipment.AssistedBodyWeight, slug = null),
    EquipmentToken(listOf("machine"), Equipment.Machine, slug = null),
)

private val strongExercises = mapOf(
    "bench press (barbell)" to StrongExercise(
        "bench-press",
        Mechanic.Compound,
        BodyPart.Chest,
        Equipment.Barbell,
        "barbell",
    ),
    "squat (barbell)" to StrongExercise(
        "squat",
        Mechanic.Compound,
        BodyPart.UpperLegs,
        Equipment.Barbell,
        "barbell",
    ),
    "squat (machine)" to StrongExercise(
        "squat-machine",
        Mechanic.Compound,
        BodyPart.UpperLegs,
        Equipment.Machine,
        "squat_machine",
    ),
    "pull up (assisted)" to StrongExercise(
        "assisted-pull-ups",
        Mechanic.Compound,
        BodyPart.Back,
        Equipment.AssistedBodyWeight,
        "assisted_pullup_machine",
    ),
    "incline bench press (dumbbell)" to StrongExercise(
        "incline-db-press",
        Mechanic.Compound,
        BodyPart.Chest,
        Equipment.Dumbbell,
        "dumbbell",
    ),
    "incline row (dumbbell)" to StrongExercise(
        "chest-supported-db-row",
        Mechanic.Compound,
        BodyPart.Back,
        Equipment.Dumbbell,
        "dumbbell",
    ),
    "incline curl (dumbbell)" to StrongExercise(
        "incline-db-curl",
        Mechanic.Isolation,
        BodyPart.UpperArms,
        Equipment.Dumbbell,
        "dumbbell",
    ),
    "lateral raise (dumbbell)" to StrongExercise(
        "lateral-raise",
        Mechanic.Isolation,
        BodyPart.Shoulders,
        Equipment.Dumbbell,
        "dumbbell",
    ),
    "lateral raise (cable)" to StrongExercise(
        "cable-lateral-raise",
        Mechanic.Isolation,
        BodyPart.Shoulders,
        Equipment.Machine,
        "cable",
    ),
    "lateral raise (machine)" to StrongExercise(
        "lateral-raise-machine",
        Mechanic.Isolation,
        BodyPart.Shoulders,
        Equipment.Machine,
        "lateral_raise_machine",
    ),
    "skullcrusher (dumbbell)" to StrongExercise(
        "db-skull-crusher",
        Mechanic.Isolation,
        BodyPart.UpperArms,
        Equipment.Dumbbell,
        "dumbbell",
    ),
    "skullcrusher (barbell)" to StrongExercise(
        "skull-crusher",
        Mechanic.Isolation,
        BodyPart.UpperArms,
        Equipment.Barbell,
        "barbell",
    ),
    "upright row (dumbbell)" to StrongExercise(
        "dumbbell-upright-row",
        Mechanic.Compound,
        BodyPart.Shoulders,
        Equipment.Dumbbell,
        "dumbbell",
    ),
    "leg extension (machine)" to StrongExercise(
        "leg-extension",
        Mechanic.Isolation,
        BodyPart.UpperLegs,
        Equipment.Machine,
        "leg_extension",
    ),
    "romanian deadlift (barbell)" to StrongExercise(
        "romanian-deadlift",
        Mechanic.Compound,
        BodyPart.UpperLegs,
        Equipment.Barbell,
        "barbell",
    ),
    "deadlift (barbell)" to StrongExercise(
        "deadlift",
        Mechanic.Compound,
        BodyPart.Back,
        Equipment.Barbell,
        "barbell",
    ),
    "overhead press (barbell)" to StrongExercise(
        "ohp",
        Mechanic.Compound,
        BodyPart.Shoulders,
        Equipment.Barbell,
        "barbell",
    ),
    "chest press (machine)" to StrongExercise(
        "chest-press-machine",
        Mechanic.Compound,
        BodyPart.Chest,
        Equipment.Machine,
        "chest_press_machine",
    ),
    "standing calf raise (machine)" to StrongExercise(
        "standing-calf-raise",
        Mechanic.Isolation,
        BodyPart.LowerLegs,
        Equipment.Machine,
        "standing_calf_raise_machine",
    ),
    "face pull (cable)" to StrongExercise(
        "face-pull",
        Mechanic.Compound,
        BodyPart.Shoulders,
        Equipment.Machine,
        "cable",
    ),
    "bulgarian split squat" to StrongExercise(
        "bulgarian-split-squat",
        Mechanic.Compound,
        BodyPart.UpperLegs,
        Equipment.Dumbbell,
        "dumbbell",
    ),
    "bicep curl (machine)" to StrongExercise(
        "machine-bicep-curl",
        Mechanic.Isolation,
        BodyPart.UpperArms,
        Equipment.Machine,
        "bicep_curl_machine",
    ),
    "seated leg curl (machine)" to StrongExercise(
        "seated-leg-curl",
        Mechanic.Isolation,
        BodyPart.UpperLegs,
        Equipment.Machine,
        "leg_curl",
    ),
    "lying leg curl (machine)" to StrongExercise(
        "leg-curl",
        Mechanic.Isolation,
        BodyPart.UpperLegs,
        Equipment.Machine,
        "leg_curl",
    ),
    "triceps press" to StrongExercise(
        "triceps-press-machine",
        Mechanic.Isolation,
        BodyPart.UpperArms,
        Equipment.Machine,
        "tricep_press_machine",
    ),
    "leg press" to StrongExercise(
        "leg-press",
        Mechanic.Compound,
        BodyPart.UpperLegs,
        Equipment.Machine,
        "leg_press",
    ),
    "dumbbell lateral raises" to StrongExercise(
        "lateral-raise",
        Mechanic.Isolation,
        BodyPart.Shoulders,
        Equipment.Dumbbell,
        "dumbbell",
    ),
    "chest fly" to StrongExercise(
        "pec-deck",
        Mechanic.Isolation,
        BodyPart.Chest,
        Equipment.Machine,
        "pec_deck",
    ),
    "chest fly (cable)" to StrongExercise(
        "cable-fly",
        Mechanic.Isolation,
        BodyPart.Chest,
        Equipment.Machine,
        "cable",
    ),
    "cable crossover" to StrongExercise(
        "cable-fly",
        Mechanic.Isolation,
        BodyPart.Chest,
        Equipment.Machine,
        "cable",
    ),
    "chest fly (band)" to StrongExercise(
        mechanic = Mechanic.Isolation,
        bodyPart = BodyPart.Chest,
    ),
    "lat pulldown (cable)" to StrongExercise(
        "lat-pulldown",
        Mechanic.Compound,
        BodyPart.Back,
        Equipment.Machine,
        "cable",
    ),
    "reverse lunges" to StrongExercise(
        "reverse-lunge",
        Mechanic.Compound,
        BodyPart.UpperLegs,
        Equipment.Dumbbell,
        "dumbbell",
    ),
    "crunch (machine)" to StrongExercise(
        "machine-seated-crunch",
        Mechanic.Isolation,
        BodyPart.Core,
        Equipment.Machine,
        "ab_crunch_machine",
    ),
    "standing calf raise (barbell)" to StrongExercise(
        "barbell-calf-raise",
        Mechanic.Isolation,
        BodyPart.LowerLegs,
        Equipment.Barbell,
        "barbell",
    ),
    "hip thrust (barbell)" to StrongExercise(
        "hip-thrust",
        Mechanic.Compound,
        BodyPart.UpperLegs,
        Equipment.Barbell,
        "barbell",
    ),
    "cable pushdown (rope)" to StrongExercise(
        "tricep-pushdown",
        Mechanic.Isolation,
        BodyPart.UpperArms,
        Equipment.Machine,
        "cable",
    ),
    "triceps extension (cable)" to StrongExercise(
        mechanic = Mechanic.Isolation,
        bodyPart = BodyPart.UpperArms,
        equipment = Equipment.Machine,
        equipmentSlug = "cable",
    ),
    "incline dumbbell overhead extension" to StrongExercise(
        "overhead-tricep-extension",
        Mechanic.Isolation,
        BodyPart.UpperArms,
        Equipment.Dumbbell,
        "dumbbell",
    ),
    "iso-lateral chest press" to StrongExercise(
        mechanic = Mechanic.Compound,
        bodyPart = BodyPart.Chest,
        equipment = Equipment.Machine,
    ),
    "iso-lateral chest press (machine)" to StrongExercise(
        mechanic = Mechanic.Compound,
        bodyPart = BodyPart.Chest,
        equipment = Equipment.Machine,
    ),
    "back extension" to StrongExercise(
        "back-extension",
        Mechanic.Isolation,
        BodyPart.Back,
        Equipment.Bodyweight,
    ),
)

data class StrongImportResult(
    val sessionHistory: List<WorkoutSession>,
    val exercises: List<ExerciseDefinition>,
    val plans: List<WorkoutPlan>,
)

fun List<StrongCsvRow>.toWorkoutSessions(
    plans: List<WorkoutPlan>,
    exerciseCatalog: List<ExerciseDefinition>,
): List<WorkoutSession> = toStrongImport(plans, exerciseCatalog).sessionHistory

fun List<StrongCsvRow>.toStrongImport(
    plans: List<WorkoutPlan>,
    exerciseCatalog: List<ExerciseDefinition>,
): StrongImportResult {
    val catalogByNormalizedName = exerciseCatalog.associateBy { it.name.normalizedExerciseName() }
    val catalogById = exerciseCatalog.associateBy { it.id }

    val parsedWorkouts = groupBy { it.workoutNumber }
        .toSortedMap()
        .map { (_, workoutRows) ->
            workoutRows.toParsedWorkout(catalogByNormalizedName, catalogById)
        }
        .filter { it.exercises.isNotEmpty() }

    val catalogIds = catalogById.keys
    val exercisesToImport = parsedWorkouts
        .asSequence()
        .flatMap { it.exercises }
        .map { it.exerciseDefinition }
        .filter { it.id !in catalogIds }
        .distinctBy { it.id }
        .toList()

    val resolvedPlans = linkedMapOf<String, WorkoutPlan>()
    val plansToImport = mutableListOf<WorkoutPlan>()
    parsedWorkouts
        .groupBy { it.planName }
        .forEach { (planName, workoutsForPlan) ->
            val representative = workoutsForPlan.representative()
            val matched = plans.findMatchingPlan(planName, representative.exerciseIds)
            if (matched != null) {
                resolvedPlans[planName] = matched
            } else {
                val imported = representative.toWorkoutPlan(
                    description = workoutsForPlan.templateNote(),
                    isArchived = workoutsForPlan.size < PLAN_ARCHIVE_BELOW_EXECUTIONS,
                )
                resolvedPlans[planName] = imported
                plansToImport += imported
            }
        }

    val sessions = parsedWorkouts.map { parsed ->
        val plan = resolvedPlans.getValue(parsed.planName)
        parsed.toWorkoutSession(plan)
    }

    return StrongImportResult(
        sessionHistory = sessions,
        exercises = exercisesToImport,
        plans = plansToImport,
    )
}

private data class ParsedWorkout(
    val workoutNumber: Int,
    val planName: String,
    val startedAt: LocalDateTime,
    val duration: Duration,
    val workoutNotes: String?,
    val exercises: List<WorkoutExercise>,
) {
    val exerciseIds: List<String> = exercises.map { it.id }
}

private fun List<ParsedWorkout>.representative(): ParsedWorkout {
    val sequenceCounts = groupingBy { it.exerciseIds }.eachCount()
    val bestSequence = sequenceCounts.maxBy { it.value }.key
    return first { it.exerciseIds == bestSequence }
}

private fun List<StrongCsvRow>.toParsedWorkout(
    exercisesByNormalizedName: Map<String, ExerciseDefinition>,
    exercisesById: Map<String, ExerciseDefinition>,
): ParsedWorkout {
    val first = first()
    return ParsedWorkout(
        workoutNumber = first.workoutNumber,
        planName = first.workoutName.trim(),
        startedAt = LocalDateTime.parse(first.date, strongDateTime),
        duration = first.durationSec.seconds,
        workoutNotes = first.workoutNotes,
        exercises = groupByExerciseOrder().mapNotNull { exerciseRows ->
            exerciseRows.toWorkoutExercise(exercisesByNormalizedName, exercisesById)
        },
    )
}

private fun ParsedWorkout.toWorkoutSession(plan: WorkoutPlan): WorkoutSession = WorkoutSession(
    planId = plan.id,
    planName = plan.name,
    note = workoutNotes,
    exercises = exercises,
    startedAt = startedAt,
    duration = duration,
)

private fun List<ParsedWorkout>.templateNote(): String? {
    val notes = mapNotNull { it.workoutNotes?.trim()?.takeIf { note -> note.isNotEmpty() } }
    if (notes.isEmpty()) return null
    val counts = notes.groupingBy { it }.eachCount()
    val maxCount = counts.maxOf { it.value }
    return notes.last { counts.getValue(it) == maxCount }
}

private fun ParsedWorkout.toWorkoutPlan(description: String?, isArchived: Boolean): WorkoutPlan =
    WorkoutPlan(
        id = WorkoutPlanId(planName.slugify()),
        name = planName,
        description = description,
        sets = exercises.map { exercise ->
            PlanedExercise(
                exercise = exercise.exerciseDefinition,
                warmupSets = exercise.warmupSets?.size ?: 0,
                sets = exercise.sets.size,
                repRange = exercise.repRange,
                restAfterWorkSet = exercise.restAfterWorkSet,
                notes = exercise.notes,
            )
        },
        isArchived = isArchived,
    )

private fun List<WorkoutPlan>.findMatchingPlan(
    strongName: String,
    strongExerciseIds: List<String>,
): WorkoutPlan? {
    val scored = map { plan ->
        val nameScore = nameSimilarity(strongName, plan.name)
        val exerciseScore = exerciseSimilarity(strongExerciseIds, plan.sets.map { it.exercise.id })
        plan to combinedPlanScore(nameScore, exerciseScore)
    }
    return scored.maxByOrNull { it.second }
        ?.takeIf { it.second >= PLAN_MATCH_THRESHOLD }
        ?.first
}

private const val PLAN_MATCH_THRESHOLD = 0.70

private const val PLAN_ARCHIVE_BELOW_EXECUTIONS = 5

private fun combinedPlanScore(nameScore: Double, exerciseScore: Double): Double =
    0.55 * nameScore + 0.45 * exerciseScore

@Suppress("ReturnCount")
private fun nameSimilarity(left: String, right: String): Double {
    val a = left.normalizedPlanName()
    val b = right.normalizedPlanName()
    if (a.isEmpty() && b.isEmpty()) return 1.0
    if (a.isEmpty() || b.isEmpty()) return 0.0
    if (a == b) return 1.0
    return 1.0 - levenshtein(a, b).toDouble() / max(a.length, b.length)
}

@Suppress("ReturnCount")
private fun exerciseSimilarity(left: List<String>, right: List<String>): Double {
    if (left.isEmpty() && right.isEmpty()) return 1.0
    if (left.isEmpty() || right.isEmpty()) return 0.0
    val leftSet = left.toSet()
    val rightSet = right.toSet()
    val jaccard = leftSet.intersect(rightSet).size.toDouble() / leftSet.union(rightSet).size
    val order = longestCommonSubsequenceLength(left, right).toDouble() / max(left.size, right.size)
    return 0.8 * jaccard + 0.2 * order
}

private fun List<StrongCsvRow>.groupByExerciseOrder(): List<List<StrongCsvRow>> {
    val blocks = mutableListOf<MutableList<StrongCsvRow>>()
    for (row in this) {
        val current = blocks.lastOrNull()
        if (current == null || current.first().exerciseName != row.exerciseName) {
            blocks += mutableListOf(row)
        } else {
            current += row
        }
    }
    return blocks
}

private fun List<StrongCsvRow>.toWorkoutExercise(
    exercisesByNormalizedName: Map<String, ExerciseDefinition>,
    exercisesById: Map<String, ExerciseDefinition>,
): WorkoutExercise? {
    val definition = resolveExercise(first().exerciseName, exercisesByNormalizedName, exercisesById)
    return toResolvedWorkoutExercise(definition)
}

private fun List<StrongCsvRow>.toResolvedWorkoutExercise(
    definition: ExerciseDefinition,
): WorkoutExercise? {
    val warmupRows = filter { it.setOrder.equals("W", ignoreCase = true) }
    val workingRows = filter { it.setOrder.toIntOrNull() != null }
    val workSets = workingRows.mapNotNull { it.toCompletedSet(definition) }
    if (workSets.isEmpty()) return null
    val reps = workSets.map { it.reps }
    val repRange = reps.min()..reps.max()

    val restAfterWorkSet = filter { it.setOrder.equals("Rest Timer", ignoreCase = true) }
        .mapNotNull { it.seconds }
        .firstOrNull()
        ?.toLong()
        ?.seconds
        ?: definition.defaultRest

    return WorkoutExercise(
        exerciseDefinition = definition,
        repRange = repRange,
        warmupSets = warmupRows
            .mapNotNull { it.toCompletedSet(definition) }
            .takeIf { it.isNotEmpty() },
        sets = workSets,
        restAfterWorkSet = restAfterWorkSet,
        notes = exerciseNotes(),
    )
}

private fun List<StrongCsvRow>.exerciseNotes(): List<String> =
    filter { it.setOrder.equals("Note", ignoreCase = true) }
        .mapNotNull { it.notes?.trim()?.takeIf { note -> note.isNotEmpty() } }

private fun StrongCsvRow.toCompletedSet(definition: ExerciseDefinition): ExerciseSet? {
    val reps = reps?.takeIf { it > 0 } ?: return null
    val kilograms = weightKg?.toFloat()
    val signed = kilograms?.let { value ->
        when {
            definition.equipment == Equipment.AssistedBodyWeight -> -abs(value)
            definition.equipment?.usesBodyWeightLoad == true -> value
            else -> abs(value)
        }
    }
    return ExerciseSet(
        exerciseDefinition = definition,
        weight = signed?.let { LoggedLoad.kilogramsOrNull(it) },
        reps = reps,
        setState = SetState.Completed(),
    )
}

@Suppress("ReturnCount")
private fun resolveExercise(
    strongName: String,
    exercisesByNormalizedName: Map<String, ExerciseDefinition>,
    exercisesById: Map<String, ExerciseDefinition>,
): ExerciseDefinition {
    val normalized = strongName.normalizedExerciseName()
    val mapped = strongExercises[normalized]
    mapped?.catalogId?.let { exercisesById[it] }?.let { return it }
    exercisesByNormalizedName[normalized]?.let { return it }

    val trimmedName = strongName.trim()
    val inferred = inferEquipment(trimmedName)
    return ExerciseDefinition(
        id = trimmedName.slugify(),
        name = trimmedName,
        bodyPart = mapped?.bodyPart,
        equipment = mapped?.equipment ?: inferred.equipment,
        mechanic = mapped?.mechanic,
        equipmentSlug = mapped?.equipmentSlug ?: inferred.slug,
        source = ExerciseSource.Import,
    )
}

private fun inferEquipment(name: String): NamedEquipment {
    val lower = name.lowercase()
    val token = equipmentTokens.firstOrNull { candidate ->
        if (candidate.matchAll) {
            candidate.needles.all { it in lower }
        } else {
            candidate.needles.any { it in lower }
        }
    } ?: return NamedEquipment()
    return NamedEquipment(token.equipment, token.slug)
}

private fun String.normalizedExerciseName(): String = lowercase()
    .replace("(rdl)", "")
    .replace(Regex("\\s+"), " ")
    .trim()

private fun String.normalizedPlanName(): String = lowercase()
    .replace(Regex("[^a-z0-9]+"), " ")
    .split(" ")
    .filter { it.isNotEmpty() && it !in planNameFillers }
    .joinToString(" ")

private fun String.slugify(): String = lowercase()
    .replace(Regex("[^a-z0-9]+"), "-")
    .trim('-')

private fun levenshtein(left: String, right: String): Int {
    val previous = IntArray(right.length + 1) { it }
    val current = IntArray(right.length + 1)
    for (i in left.indices) {
        current[0] = i + 1
        for (j in right.indices) {
            val substitution = previous[j] + if (left[i] == right[j]) 0 else 1
            current[j + 1] = minOf(current[j] + 1, previous[j + 1] + 1, substitution)
        }
        for (j in previous.indices) previous[j] = current[j]
    }
    return previous[right.length]
}

private fun longestCommonSubsequenceLength(left: List<String>, right: List<String>): Int {
    val dp = Array(left.size + 1) { IntArray(right.size + 1) }
    for (i in left.indices) {
        for (j in right.indices) {
            dp[i + 1][j + 1] = if (left[i] == right[j]) {
                dp[i][j] + 1
            } else {
                max(dp[i + 1][j], dp[i][j + 1])
            }
        }
    }
    return dp[left.size][right.size]
}
