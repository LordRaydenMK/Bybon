package dev.sanastasov.bybon.workout.domain

import dev.sanastasov.bybon.account.domain.UserId
import java.time.Instant

/** SignIn and app start both read the whole exercise cloud in this slice. */
enum class ExerciseSyncStart { SignIn, Incremental }

data class ExerciseSyncCommand(
    val uid: UserId,
    val start: ExerciseSyncStart,
)

/**
 * Completed: this call finished.
 * A remote read or write that does not finish throws [ExerciseSyncException]. Pending ops stay.
 */
sealed interface ExerciseSyncResult {
    data object Completed : ExerciseSyncResult
}

/** The remote read or write did not finish. [cause] is the failure that stopped it. */
class ExerciseSyncException(
    cause: Throwable,
) : Exception(cause)

/** An invalid cloud document. The exercise slice fails and pending rows stay. */
class InvalidExerciseDocument(
    message: String,
) : Exception(message)

data class ExerciseBackupStatus(
    val pending: Boolean = false,
    val lastSuccess: Instant? = null,
    val syncFailure: ExerciseSyncException? = null,
)

/** An exercise waiting to be written. */
sealed class ExerciseSyncOp {
    abstract val exerciseId: String

    data class Upsert(
        override val exerciseId: String,
    ) : ExerciseSyncOp()

    data class Delete(
        override val exerciseId: String,
    ) : ExerciseSyncOp()
}
