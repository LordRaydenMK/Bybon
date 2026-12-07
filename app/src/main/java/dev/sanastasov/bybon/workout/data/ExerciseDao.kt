package dev.sanastasov.bybon.workout.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {

    // rowid keeps shipped seed order and appends later imports.
    @Query("SELECT * FROM exercise ORDER BY rowid")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise WHERE id IN (:exerciseIds) ORDER BY rowid")
    fun observeExercisesByIds(exerciseIds: List<String>): Flow<List<ExerciseEntity>>

    // :sort is ExerciseSort.name. TimesPerformed counts a session once when every set is completed.
    @Query(
        """
        SELECT exercise.*
        FROM exercise
        LEFT JOIN (
            SELECT se.exercise_id AS exercise_id,
                   COUNT(*) AS times_performed
            FROM workout_session_exercise se
            WHERE EXISTS (
                SELECT 1 FROM workout_set ws
                WHERE ws.session_exercise_id = se.id
            )
            AND NOT EXISTS (
                SELECT 1 FROM workout_set ws
                WHERE ws.session_exercise_id = se.id
                  AND ws.set_state != 'Completed'
            )
            GROUP BY se.exercise_id
        ) performed ON performed.exercise_id = exercise.id
        ORDER BY
            CASE
                WHEN :sort = 'TimesPerformed' THEN COALESCE(performed.times_performed, 0)
            END DESC,
            exercise.rowid
        """,
    )
    fun observeAll(sort: String): Flow<List<ExerciseEntity>>

    @Query(
        """
        SELECT exercise.*
        FROM exercise
        LEFT JOIN (
            SELECT se.exercise_id AS exercise_id,
                   COUNT(*) AS times_performed
            FROM workout_session_exercise se
            WHERE EXISTS (
                SELECT 1 FROM workout_set ws
                WHERE ws.session_exercise_id = se.id
            )
            AND NOT EXISTS (
                SELECT 1 FROM workout_set ws
                WHERE ws.session_exercise_id = se.id
                  AND ws.set_state != 'Completed'
            )
            GROUP BY se.exercise_id
        ) performed ON performed.exercise_id = exercise.id
        WHERE exercise.id IN (:exerciseIds)
        ORDER BY
            CASE
                WHEN :sort = 'TimesPerformed' THEN COALESCE(performed.times_performed, 0)
            END DESC,
            exercise.rowid
        """,
    )
    fun observeExercisesByIds(exerciseIds: List<String>, sort: String): Flow<List<ExerciseEntity>>

    @Query("SELECT id FROM exercise")
    suspend fun ids(): List<String>

    @Query("SELECT id FROM exercise WHERE source != :source")
    suspend fun idsWhereSourceIsNot(source: String): List<String>

    @Query("SELECT repdb_commit FROM repdb_catalog ORDER BY id DESC LIMIT 1")
    suspend fun catalogCommit(): String?

    @Upsert
    suspend fun upsertAll(entities: List<ExerciseEntity>)

    @Insert
    suspend fun insertCatalog(catalog: RepdbCatalogEntity)
}
