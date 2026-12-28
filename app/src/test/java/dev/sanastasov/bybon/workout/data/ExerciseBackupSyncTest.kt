package dev.sanastasov.bybon.workout.data

import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.ExerciseSource
import dev.sanastasov.bybon.workout.domain.ExerciseSyncCommand
import dev.sanastasov.bybon.workout.domain.ExerciseSyncException
import dev.sanastasov.bybon.workout.domain.ExerciseSyncResult
import dev.sanastasov.bybon.workout.domain.ExerciseSyncStart
import dev.sanastasov.bybon.workout.domain.InvalidExerciseDocument
import dev.sanastasov.bybon.workout.sync.ExerciseCloud
import dev.sanastasov.bybon.workout.sync.ExerciseUpload
import dev.sanastasov.bybon.workout.sync.RemoteExercise
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ExerciseBackupSyncTest {

    @Test
    fun `an empty cloud on sign-in uploads import exercises and skips shipped`() = runTest {
        val exerciseDao = FakeExerciseDao()
        val syncDao = FakeExerciseSyncDao()
        val cloud = FakeExerciseCloud()
        exerciseDao.upsertAll(
            listOf(
                shipped().toEntity(),
                imported().toEntity(),
            ),
        )
        syncDao.upsertOp(ExerciseSyncOpEntity("some-new-lift", ExerciseSyncOpEntity.UPSERT))
        val repository = repository(exerciseDao, syncDao, cloud)

        val result = repository.sync(ExerciseSyncCommand(UserId("uid"), ExerciseSyncStart.SignIn))

        assert(result == ExerciseSyncResult.Completed)
        assert(cloud.writes.single().map { it.id } == listOf("some-new-lift"))
        assert(syncDao.observeOps().first().isEmpty())
        assert(syncDao.observeState().first()?.lastSyncedUid == "uid")
        assert(repository.backupStatus().first().lastSuccess == Instant.ofEpochMilli(1_000))
    }

    @Test
    fun `an empty cloud with only shipped rows writes nothing`() = runTest {
        val exerciseDao = FakeExerciseDao()
        val cloud = FakeExerciseCloud()
        exerciseDao.upsertAll(listOf(shipped().toEntity()))
        val repository = repository(exerciseDao, FakeExerciseSyncDao(), cloud)

        val result = repository.sync(ExerciseSyncCommand(UserId("uid"), ExerciseSyncStart.SignIn))

        assert(result == ExerciseSyncResult.Completed)
        assert(cloud.writes.isEmpty())
    }

    @Test
    fun `a live cloud document leaves the phone and the backup unchanged`() = runTest {
        val exerciseDao = FakeExerciseDao()
        val syncDao = FakeExerciseSyncDao()
        val cloud = FakeExerciseCloud()
        exerciseDao.upsertAll(listOf(imported().toEntity()))
        syncDao.upsertOp(ExerciseSyncOpEntity("some-new-lift", ExerciseSyncOpEntity.UPSERT))
        cloud.all = listOf(remote(imported()))
        val repository = repository(exerciseDao, syncDao, cloud)

        val result = repository.sync(ExerciseSyncCommand(UserId("uid"), ExerciseSyncStart.SignIn))

        assert(result == ExerciseSyncResult.Completed)
        assert(cloud.writes.isEmpty())
        assert(syncDao.observeOps().first().isNotEmpty())
        assert(exerciseDao.byId("some-new-lift")?.toDefinition() == imported())
    }

    @Test
    fun `an invalid document fails the slice and keeps pending rows`() = runTest {
        val exerciseDao = FakeExerciseDao()
        val syncDao = FakeExerciseSyncDao()
        val cloud = FakeExerciseCloud()
        exerciseDao.upsertAll(listOf(imported().toEntity()))
        syncDao.upsertOp(ExerciseSyncOpEntity("some-new-lift", ExerciseSyncOpEntity.UPSERT))
        cloud.failInvalid = true
        val repository = repository(exerciseDao, syncDao, cloud)

        val failure = try {
            repository.sync(ExerciseSyncCommand(UserId("uid"), ExerciseSyncStart.SignIn))
            error("Expected the invalid document to throw")
        } catch (cause: ExerciseSyncException) {
            cause
        }

        assert(failure.cause is InvalidExerciseDocument)
        assert(syncDao.observeOps().first().isNotEmpty())
        assert(cloud.writes.isEmpty())
        assert(repository.backupStatus().first().syncFailure != null)
    }

    private fun repository(
        exerciseDao: FakeExerciseDao,
        syncDao: FakeExerciseSyncDao,
        cloud: FakeExerciseCloud,
    ) = ExerciseBackupRepositoryImpl(
        exerciseDao = exerciseDao,
        syncDao = syncDao,
        cloud = cloud,
        seedCatalog = {},
        instantProvider = { Instant.ofEpochMilli(1_000) },
    )

    private fun shipped() = ExerciseDefinition(id = "bench-press", name = "Bench Press")

    private fun imported() = ExerciseDefinition(
        id = "some-new-lift",
        name = "Some New Lift",
        source = ExerciseSource.Import,
    )

    private fun remote(definition: ExerciseDefinition) = RemoteExercise(
        id = definition.id,
        definition = definition,
        deleted = false,
        updatedAt = Instant.ofEpochMilli(1),
    )
}

private class FakeExerciseCloud : ExerciseCloud {
    var all: List<RemoteExercise> = emptyList()
    var failInvalid: Boolean = false
    val writes = mutableListOf<List<ExerciseUpload>>()

    override suspend fun readAll(uid: String): List<RemoteExercise> {
        if (failInvalid) throw InvalidExerciseDocument("bad doc")
        return all
    }

    override suspend fun write(uid: String, documents: List<ExerciseUpload>) {
        writes += documents
    }
}
