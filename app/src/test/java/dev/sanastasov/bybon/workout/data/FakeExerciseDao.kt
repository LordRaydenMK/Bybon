package dev.sanastasov.bybon.workout.data

import dev.sanastasov.bybon.workout.domain.ExerciseQuery
import dev.sanastasov.bybon.workout.domain.matchesExerciseQuery
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class FakeExerciseDao : ExerciseDao {

    private val rows = MutableStateFlow<List<ExerciseEntity>>(emptyList())
    private var catalogCommit: String? = null
    var timesPerformed: Flow<Map<String, Int>> = flowOf(emptyMap())

    override fun observeAll(
        escapedQuery: String,
        compactQuery: String,
    ): Flow<List<ExerciseEntity>> = rows.map { list ->
        list.filter { it.matchesStoredSearch(escapedQuery, compactQuery) }
    }

    override fun observeExercisesByIds(
        exerciseIds: List<String>,
        escapedQuery: String,
        compactQuery: String,
    ): Flow<List<ExerciseEntity>> = rows.map { list ->
        val wanted = exerciseIds.toSet()
        list.filter { entity ->
            entity.id in wanted && entity.matchesStoredSearch(escapedQuery, compactQuery)
        }
    }

    override fun observeAllByTimesPerformed(
        escapedQuery: String,
        compactQuery: String,
    ): Flow<List<ExerciseEntity>> = combine(rows, timesPerformed) { list, counts ->
        list.filter { it.matchesStoredSearch(escapedQuery, compactQuery) }
            .sortedWith(compareByDescending { counts[it.id] ?: 0 })
    }

    override suspend fun all(): List<ExerciseEntity> = rows.value

    override suspend fun byId(id: String): ExerciseEntity? = rows.value.firstOrNull { it.id == id }

    override suspend fun ids(): List<String> = rows.value.map { it.id }

    override suspend fun idsWhereSourceIsNot(source: String): List<String> =
        rows.value.filter { it.source != source }.map { it.id }

    override suspend fun catalogCommit(): String? = catalogCommit

    override suspend fun upsertAll(entities: List<ExerciseEntity>) {
        if (entities.isEmpty()) return
        val current = rows.value.toMutableList()
        for (entity in entities) {
            val index = current.indexOfFirst { it.id == entity.id }
            if (index >= 0) {
                current[index] = entity
            } else {
                current += entity
            }
        }
        rows.value = current
    }

    override suspend fun insertCatalog(catalog: RepdbCatalogEntity) {
        catalogCommit = catalog.commit
    }

    private fun ExerciseEntity.matchesStoredSearch(
        escapedQuery: String,
        compactQuery: String,
    ): Boolean {
        if (escapedQuery.isEmpty()) {
            check(compactQuery.isEmpty())
            return true
        }
        check(compactQuery.isNotEmpty())
        return toDefinition().matchesExerciseQuery(ExerciseQuery(escapedQuery.unescapeLike()))
    }
}
