package dev.sanastasov.bybon.workout.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import dev.sanastasov.bybon.workout.domain.ExerciseImages
import dev.sanastasov.bybon.workout.sync.ExerciseCloud
import dev.sanastasov.bybon.workout.sync.ExerciseDocumentFields
import dev.sanastasov.bybon.workout.sync.ExerciseUpload
import dev.sanastasov.bybon.workout.sync.RemoteExercise
import dev.sanastasov.bybon.workout.sync.parseExerciseDocument
import kotlinx.coroutines.tasks.await

class FirestoreExerciseCloud(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : ExerciseCloud {

    override suspend fun readAll(uid: String): List<RemoteExercise> =
        exercises(uid).get().await().documents.map { it.toRemote() }

    override suspend fun write(uid: String, documents: List<ExerciseUpload>) {
        require(documents.isNotEmpty()) { "Nothing to write" }
        documents.chunked(WRITE_CHUNK).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { upload ->
                batch.set(exercises(uid).document(upload.id), upload.toDocument())
            }
            batch.commit().await()
        }
    }

    private fun exercises(uid: String) =
        firestore.collection("users").document(uid).collection("exercises")

    private companion object {
        const val WRITE_CHUNK = 400
    }
}

private fun DocumentSnapshot.toRemote(): RemoteExercise = parseExerciseDocument(
    id = id,
    fields = ExerciseDocumentFields(
        name = getString("name"),
        source = getString("source"),
        bodyPart = getString("bodyPart"),
        equipment = getString("equipment"),
        mechanic = getString("mechanic"),
        primaryMuscles = stringList("primaryMuscles"),
        secondaryMuscles = stringList("secondaryMuscles"),
        equipmentSlug = getString("equipmentSlug"),
        forceType = getString("forceType"),
        difficulty = getString("difficulty"),
        tags = stringList("tags"),
        description = getString("description"),
        instructions = stringList("instructions"),
        tips = stringList("tips"),
        imageStart = getString("imageStart"),
        imagePeak = getString("imagePeak"),
        imageMain = getString("imageMain"),
        deleted = getBoolean("deleted") ?: false,
        updatedAt = getTimestamp("updatedAt")?.toInstant(),
    ),
)

@Suppress("UNCHECKED_CAST")
private fun DocumentSnapshot.stringList(field: String): List<String>? {
    val value = get(field) ?: return null
    return (value as? List<*>)?.map { it.toString() }
}

private fun ExerciseUpload.toDocument(): Map<String, Any?> {
    val definition = definition
    val images = definition?.images
    val (imageStart, imagePeak, imageMain) = when (images) {
        is ExerciseImages.StartAndPeak -> Triple(
            images.start.toString(),
            images.peak.toString(),
            null,
        )

        is ExerciseImages.Main -> Triple(null, null, images.main.toString())

        null -> Triple(null, null, null)
    }
    return mapOf(
        "name" to definition?.name,
        "source" to definition?.source?.stored,
        "bodyPart" to definition?.bodyPart?.name,
        "equipment" to definition?.equipment?.name,
        "mechanic" to definition?.mechanic?.name,
        "primaryMuscles" to definition?.primaryMuscles,
        "secondaryMuscles" to definition?.secondaryMuscles,
        "equipmentSlug" to definition?.equipmentSlug,
        "forceType" to definition?.forceType?.name,
        "difficulty" to definition?.difficulty?.name,
        "tags" to definition?.tags,
        "description" to definition?.description,
        "instructions" to definition?.instructions,
        "tips" to definition?.tips,
        "imageStart" to imageStart,
        "imagePeak" to imagePeak,
        "imageMain" to imageMain,
        "deleted" to deleted,
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}
