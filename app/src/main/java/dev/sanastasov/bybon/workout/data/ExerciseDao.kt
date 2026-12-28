package dev.sanastasov.bybon.workout.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

// Name, body part, equipment, equipment slug, and muscle lists.
// The compact pattern ignores spaces in the query and spaces or underscores in the column,
// so "upper arms" matches UpperArms and "biceps brachii" matches biceps_brachii.
private const val EXERCISE_TEXT_MATCH = """
    (
        name LIKE '%' || :escapedQuery || '%' ESCAPE '\' OR
        IFNULL(body_part, '') LIKE '%' || :escapedQuery || '%' ESCAPE '\' OR
        IFNULL(equipment, '') LIKE '%' || :escapedQuery || '%' ESCAPE '\' OR
        IFNULL(equipment_slug, '') LIKE '%' || :escapedQuery || '%' ESCAPE '\' OR
        primary_muscles LIKE '%' || :escapedQuery || '%' ESCAPE '\' OR
        secondary_muscles LIKE '%' || :escapedQuery || '%' ESCAPE '\' OR
        REPLACE(name, ' ', '') LIKE '%' || :compactQuery || '%' ESCAPE '\' OR
        REPLACE(IFNULL(body_part, ''), ' ', '') LIKE '%' || :compactQuery || '%' ESCAPE '\' OR
        REPLACE(IFNULL(equipment, ''), ' ', '') LIKE '%' || :compactQuery || '%' ESCAPE '\' OR
        REPLACE(IFNULL(equipment_slug, ''), '_', '') LIKE '%' || :compactQuery || '%' ESCAPE '\' OR
        REPLACE(primary_muscles, '_', '') LIKE '%' || :compactQuery || '%' ESCAPE '\' OR
        REPLACE(secondary_muscles, '_', '') LIKE '%' || :compactQuery || '%' ESCAPE '\'
    )
"""

@Dao
interface ExerciseDao {

    // rowid keeps shipped seed order and appends later imports.
    // An empty escaped query skips the text filter.
    @Query(
        """
        SELECT * FROM exercise
        WHERE :escapedQuery = '' OR $EXERCISE_TEXT_MATCH
        ORDER BY rowid
        """,
    )
    fun observeAll(escapedQuery: String, compactQuery: String): Flow<List<ExerciseEntity>>

    @Query(
        """
        SELECT * FROM exercise
        WHERE id IN (:exerciseIds) AND (:escapedQuery = '' OR $EXERCISE_TEXT_MATCH)
        ORDER BY rowid
        """,
    )
    fun observeExercisesByIds(
        exerciseIds: List<String>,
        escapedQuery: String,
        compactQuery: String,
    ): Flow<List<ExerciseEntity>>

    // A session counts once when every set of that exercise is completed.
    @Query(
        """
        SELECT * FROM exercise
        WHERE :escapedQuery = '' OR $EXERCISE_TEXT_MATCH
        ORDER BY (
            SELECT COUNT(*)
            FROM workout_session_exercise se
            WHERE se.exercise_id = exercise.id
              AND EXISTS (
                  SELECT 1 FROM workout_set ws
                  WHERE ws.session_exercise_id = se.id
              )
              AND NOT EXISTS (
                  SELECT 1 FROM workout_set ws
                  WHERE ws.session_exercise_id = se.id
                    AND ws.set_state != 'Completed'
              )
        ) DESC, rowid
        """,
    )
    fun observeAllByTimesPerformed(
        escapedQuery: String,
        compactQuery: String,
    ): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise")
    suspend fun all(): List<ExerciseEntity>

    @Query("SELECT * FROM exercise WHERE id = :id")
    suspend fun byId(id: String): ExerciseEntity?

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
