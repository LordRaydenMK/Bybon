package dev.sanastasov.bybon.workout.domain

/** Where an exercise definition came from. Shipped rows stay in the app binary. */
enum class ExerciseSource {
    Shipped,
    Import,
    User,
    ;

    val stored: String
        get() = when (this) {
            Shipped -> "shipped"
            Import -> "import"
            User -> "user"
        }
}

fun String.toExerciseSourceOrNull(): ExerciseSource? = when (this) {
    "shipped" -> ExerciseSource.Shipped
    "import" -> ExerciseSource.Import
    "user" -> ExerciseSource.User
    else -> null
}
