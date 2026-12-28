package dev.sanastasov.bybon.data

import androidx.room3.AutoMigration
import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase
import dev.sanastasov.bybon.bodyweight.data.DietPhaseDao
import dev.sanastasov.bybon.bodyweight.data.DietPhaseEntity
import dev.sanastasov.bybon.bodyweight.data.WeightDao
import dev.sanastasov.bybon.bodyweight.data.WeightEntryEntity
import dev.sanastasov.bybon.bodyweight.data.WeightSyncDao
import dev.sanastasov.bybon.bodyweight.data.WeightSyncOpEntity
import dev.sanastasov.bybon.bodyweight.data.WeightSyncStateEntity
import dev.sanastasov.bybon.data.converter.LocalDateConverter
import dev.sanastasov.bybon.data.converter.LocalDateTimeConverter
import dev.sanastasov.bybon.workout.data.ExerciseDao
import dev.sanastasov.bybon.workout.data.ExerciseEntity
import dev.sanastasov.bybon.workout.data.ExerciseSyncDao
import dev.sanastasov.bybon.workout.data.ExerciseSyncOpEntity
import dev.sanastasov.bybon.workout.data.ExerciseSyncStateEntity
import dev.sanastasov.bybon.workout.data.RepdbCatalogEntity
import dev.sanastasov.bybon.workout.data.WorkoutPlanDao
import dev.sanastasov.bybon.workout.data.WorkoutPlanEntity
import dev.sanastasov.bybon.workout.data.WorkoutPlanExerciseEntity
import dev.sanastasov.bybon.workout.data.WorkoutSessionDao
import dev.sanastasov.bybon.workout.data.WorkoutSessionEntity
import dev.sanastasov.bybon.workout.data.WorkoutSessionExerciseEntity
import dev.sanastasov.bybon.workout.data.WorkoutSetEntity

@Database(
    entities = [
        WeightEntryEntity::class,
        DietPhaseEntity::class,
        ExerciseEntity::class,
        RepdbCatalogEntity::class,
        WorkoutPlanEntity::class,
        WorkoutPlanExerciseEntity::class,
        WorkoutSessionEntity::class,
        WorkoutSessionExerciseEntity::class,
        WorkoutSetEntity::class,
        WeightSyncOpEntity::class,
        WeightSyncStateEntity::class,
        ExerciseSyncOpEntity::class,
        ExerciseSyncStateEntity::class,
    ],
    version = 11,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 8, to = 9),
        AutoMigration(from = 10, to = 11),
    ],
)
@ColumnTypeConverters(LocalDateConverter::class, LocalDateTimeConverter::class)
abstract class BybonDatabase : RoomDatabase() {
    abstract fun weightEntryDao(): WeightDao
    abstract fun dietPhaseDao(): DietPhaseDao
    abstract fun weightSyncDao(): WeightSyncDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun exerciseSyncDao(): ExerciseSyncDao
    abstract fun workoutPlanDao(): WorkoutPlanDao
    abstract fun workoutSessionDao(): WorkoutSessionDao
}
