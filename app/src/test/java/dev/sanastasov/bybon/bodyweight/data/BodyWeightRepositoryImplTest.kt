package dev.sanastasov.bybon.bodyweight.data

import dev.sanastasov.bybon.account.FakeAccountAuth
import dev.sanastasov.bybon.account.domain.AccountUser
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.BodyWeight
import dev.sanastasov.bybon.bodyweight.BodyWeightEntry
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncScheduler
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import dev.sanastasov.bybon.bodyweight.sync.RemoteWeight
import dev.sanastasov.bybon.bodyweight.sync.WeightCloud
import dev.sanastasov.bybon.bodyweight.sync.WeightUpload
import dev.sanastasov.bybon.workout.data.FakeWeightDao
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test

class BodyWeightRepositoryImplTest {

    @Test
    fun `same-day save replaces the row and enqueues an upsert`() = runTest {
        val syncDao = FakeWeightSyncDao()
        val repository = repository(syncDao)
        val date = LocalDate.of(2026, 11, 8)

        repository.insert(BodyWeightEntry(date, BodyWeight(6500)))
        repository.insert(BodyWeightEntry(date, BodyWeight(6550)))

        val stored = repository.entries().first().single()
        assert(stored.weight.value == 6550)
        val op = syncDao.observeOps().first().single()
        assert(op.date == date)
        assert(op.kind == WeightSyncOpEntity.UPSERT)
        assert(op.weight == 6550)
        assert(repository.backupStatus().first().pending)
        assert(scheduler.starts == listOf(WeightSyncStart.Incremental, WeightSyncStart.Incremental))
    }

    @Test
    fun `delete removes the row and enqueues a delete`() = runTest {
        val syncDao = FakeWeightSyncDao()
        val repository = repository(syncDao)
        val entry = BodyWeightEntry(LocalDate.of(2026, 11, 8), BodyWeight(6500))
        repository.insert(entry)

        repository.deleteEntry(entry)

        assert(repository.entries().first().isEmpty())
        val op = syncDao.observeOps().first().single()
        assert(op.date == entry.date)
        assert(op.kind == WeightSyncOpEntity.DELETE)
        assert(op.weight == null)
        assert(scheduler.starts == listOf(WeightSyncStart.Incremental, WeightSyncStart.Incremental))
    }

    @Test
    fun `a signed-out save keeps the op and does not request a sync`() = runTest {
        val scheduler = RecordingWeightSyncScheduler()
        val syncDao = FakeWeightSyncDao()
        val repository = BodyWeightRepositoryImpl(
            FakeWeightDao(),
            FakeDietPhaseDao(),
            syncDao,
            UnusedWeightCloud,
            FakeAccountAuth(),
            scheduler,
        )

        repository.insert(BodyWeightEntry(LocalDate.of(2026, 11, 8), BodyWeight(6500)))

        assert(scheduler.starts.isEmpty())
        assert(syncDao.observeOps().first().single().kind == WeightSyncOpEntity.UPSERT)
    }

    private val scheduler = RecordingWeightSyncScheduler()
    private val auth = FakeAccountAuth(AccountUser(UserId("uid"), "stolea@gmail.com"))

    private fun TestScope.repository(syncDao: WeightSyncDao = FakeWeightSyncDao()) =
        BodyWeightRepositoryImpl(
            FakeWeightDao(),
            FakeDietPhaseDao(),
            syncDao,
            UnusedWeightCloud,
            auth,
            scheduler,
        )
}

private class RecordingWeightSyncScheduler : WeightSyncScheduler {
    val starts = mutableListOf<WeightSyncStart>()

    override fun request(start: WeightSyncStart) {
        starts += start
    }

    override fun cancel() = Unit
}

private class FakeDietPhaseDao : DietPhaseDao {
    private val phases = MutableStateFlow<List<DietPhaseEntity>>(emptyList())

    override fun phases(): Flow<List<DietPhaseEntity>> = phases

    override suspend fun upsert(entity: DietPhaseEntity) {
        phases.update { current -> current.filterNot { it.id == entity.id } + entity }
    }
}

private object UnusedWeightCloud : WeightCloud {
    override suspend fun readAll(uid: String): List<RemoteWeight> = error("No cloud")

    override suspend fun readUpdatedAfter(uid: String, cursor: Instant): List<RemoteWeight> =
        error("No cloud")

    override suspend fun write(uid: String, documents: List<WeightUpload>) = error("No cloud")
}
