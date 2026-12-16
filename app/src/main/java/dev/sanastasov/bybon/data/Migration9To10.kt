package dev.sanastasov.bybon.data

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

internal object Migration9To10 : Migration(9, 10) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE `workout_set` ADD COLUMN `load_sign` INTEGER NOT NULL DEFAULT 1",
        )
        connection.execSQL(
            "ALTER TABLE `workout_set` ADD COLUMN `previous_load_sign` INTEGER NOT NULL DEFAULT 1",
        )
        connection.execSQL(
            """
            UPDATE `workout_set`
            SET `load_sign` = -1,
                `previous_load_sign` = -1
            WHERE `session_exercise_id` IN (
                SELECT `workout_session_exercise`.`id`
                FROM `workout_session_exercise`
                INNER JOIN `exercise`
                    ON `exercise`.`id` = `workout_session_exercise`.`exercise_id`
                WHERE `exercise`.`equipment` = 'AssistedBodyWeight'
            )
            """.trimIndent(),
        )
    }
}
