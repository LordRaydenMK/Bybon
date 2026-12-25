package dev.sanastasov.bybon.data

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

internal object Migration9To10 : Migration(9, 10) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(negateAssisted("weight"))
        connection.execSQL(negateAssisted("previous_weight"))
    }
}

private fun negateAssisted(column: String): String = """
    UPDATE `workout_set`
    SET `$column` = -`$column`
    WHERE `$column` > 0
      AND `session_exercise_id` IN (
        SELECT `workout_session_exercise`.`id`
        FROM `workout_session_exercise`
        INNER JOIN `exercise`
            ON `exercise`.`id` = `workout_session_exercise`.`exercise_id`
        WHERE `exercise`.`equipment` = 'AssistedBodyWeight'
      )
""".trimIndent()
