package dev.sanastasov.bybon.workout.sync

import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import java.time.Instant

data class RemoteExercise(
    val id: String,
    val definition: ExerciseDefinition?,
    val deleted: Boolean,
    val updatedAt: Instant,
) {
    init {
        require(id.isNotBlank()) { "Exercise document id is blank" }
        require(deleted || definition != null) { "A live backup exercise is missing" }
    }
}

data class ExerciseUpload(
    val id: String,
    val definition: ExerciseDefinition?,
    val deleted: Boolean,
) {
    init {
        require(id.isNotBlank()) { "Exercise upload id is blank" }
        require(
            deleted || definition != null,
        ) { "A live exercise upload is missing its definition" }
    }
}
