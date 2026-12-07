package dev.sanastasov.bybon.workout.data

import dev.sanastasov.bybon.workout.domain.ExerciseSort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class FakeExerciseDao : ExerciseDao {

    private val rows = MutableStateFlow<List<ExerciseEntity>>(emptyList())
    private var catalogCommit: String? = null
    var timesPerformed: Flow<Map<String, Int>> = flowOf(emptyMap())

    override fun observeAll(): Flow<List<ExerciseEntity>> = rows

    override fun observeExercisesByIds(exerciseIds: List<String>): Flow<List<ExerciseEntity>> =
        rows.map { list ->
            val wanted = exerciseIds.toSet()
            list.filter { it.id in wanted }
        }

    override fun observeAll(sort: String): Flow<List<ExerciseEntity>> = ordered(sort) { it }

    override fun observeExercisesByIds(
        exerciseIds: List<String>,
        sort: String,
    ): Flow<List<ExerciseEntity>> = ordered(sort) { list ->
        val wanted = exerciseIds.toSet()
        list.filter { it.id in wanted }
    }

    private fun ordered(
        sort: String,
        select: (List<ExerciseEntity>) -> List<ExerciseEntity>,
    ): Flow<List<ExerciseEntity>> = combine(rows, timesPerformed) { list, counts ->
        val selected = select(list)
        if (sort == ExerciseSort.TimesPerformed.name) {
            selected.sortedWith(compareByDescending { counts[it.id] ?: 0 })
        } else {
            selected
        }
    }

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
}
