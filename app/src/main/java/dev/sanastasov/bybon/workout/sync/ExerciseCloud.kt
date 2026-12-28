package dev.sanastasov.bybon.workout.sync

interface ExerciseCloud {
    suspend fun readAll(uid: String): List<RemoteExercise>

    /** [documents] must not be empty. */
    suspend fun write(uid: String, documents: List<ExerciseUpload>)
}
