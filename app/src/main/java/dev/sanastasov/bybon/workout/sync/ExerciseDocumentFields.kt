package dev.sanastasov.bybon.workout.sync

import dev.sanastasov.bybon.workout.domain.BodyPart
import dev.sanastasov.bybon.workout.domain.Difficulty
import dev.sanastasov.bybon.workout.domain.Equipment
import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.ExerciseImages
import dev.sanastasov.bybon.workout.domain.ExerciseSource
import dev.sanastasov.bybon.workout.domain.ForceType
import dev.sanastasov.bybon.workout.domain.InvalidExerciseDocument
import dev.sanastasov.bybon.workout.domain.Mechanic
import dev.sanastasov.bybon.workout.domain.toExerciseSourceOrNull
import java.time.Instant
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

data class ExerciseDocumentFields(
    val name: String?,
    val source: String?,
    val bodyPart: String?,
    val equipment: String?,
    val mechanic: String?,
    val primaryMuscles: List<String>?,
    val secondaryMuscles: List<String>?,
    val equipmentSlug: String?,
    val forceType: String?,
    val difficulty: String?,
    val tags: List<String>?,
    val description: String?,
    val instructions: List<String>?,
    val tips: List<String>?,
    val imageStart: String?,
    val imagePeak: String?,
    val imageMain: String?,
    val deleted: Boolean,
    val updatedAt: Instant?,
)

fun parseExerciseDocument(id: String, fields: ExerciseDocumentFields): RemoteExercise {
    if (id.isBlank()) invalid("Exercise document id is blank")
    val updatedAt = fields.updatedAt ?: invalid("Exercise document is missing updatedAt")
    if (fields.deleted) {
        return RemoteExercise(
            id = id,
            definition = null,
            deleted = true,
            updatedAt = updatedAt,
        )
    }
    val source = fields.source?.toExerciseSourceOrNull()
        ?: invalid("Exercise document has unknown source")
    if (source == ExerciseSource.Shipped) invalid("Shipped exercises are not backed up")
    val name = fields.name ?: invalid("Exercise document is missing a name")
    val definition = runCatching {
        ExerciseDefinition(
            id = id,
            name = name,
            bodyPart = fields.bodyPart?.let(BodyPart::valueOf),
            equipment = fields.equipment?.let(Equipment::valueOf),
            mechanic = fields.mechanic?.let(Mechanic::valueOf),
            primaryMuscles = fields.primaryMuscles.orEmpty(),
            secondaryMuscles = fields.secondaryMuscles.orEmpty(),
            equipmentSlug = fields.equipmentSlug,
            forceType = fields.forceType?.let(ForceType::valueOf),
            difficulty = fields.difficulty?.let(Difficulty::valueOf),
            tags = fields.tags.orEmpty(),
            description = fields.description,
            instructions = fields.instructions,
            tips = fields.tips,
            images = images(fields.imageStart, fields.imagePeak, fields.imageMain),
            source = source,
        )
    }.getOrElse { cause ->
        invalid(cause.message ?: "Exercise document failed the id or name invariants")
    }
    return RemoteExercise(
        id = id,
        definition = definition,
        deleted = false,
        updatedAt = updatedAt,
    )
}

private fun images(start: String?, peak: String?, main: String?): ExerciseImages? = when {
    start != null && peak != null -> ExerciseImages.StartAndPeak(
        start = start.toHttpUrlOrNull() ?: invalid("Exercise image URL is invalid"),
        peak = peak.toHttpUrlOrNull() ?: invalid("Exercise image URL is invalid"),
    )

    main != null -> ExerciseImages.Main(
        main = main.toHttpUrlOrNull() ?: invalid("Exercise image URL is invalid"),
    )

    else -> null
}

private fun invalid(message: String): Nothing = throw InvalidExerciseDocument(message)
