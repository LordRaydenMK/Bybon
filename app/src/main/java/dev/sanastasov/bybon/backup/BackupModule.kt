package dev.sanastasov.bybon.backup

import dev.sanastasov.bybon.backup.data.BackupRepositoryImpl
import dev.sanastasov.bybon.backup.domain.BackupNotifier
import dev.sanastasov.bybon.backup.domain.BackupRepository
import dev.sanastasov.bybon.backup.domain.BackupScheduler
import dev.sanastasov.bybon.bodyweight.domain.BodyWeightRepository
import dev.sanastasov.bybon.data.DbModule
import dev.sanastasov.bybon.workout.data.ExerciseBackupRepositoryImpl
import dev.sanastasov.bybon.workout.domain.ExerciseBackupRepository
import dev.sanastasov.bybon.workout.domain.WorkoutsRepository
import dev.sanastasov.bybon.workout.sync.ExerciseCloud
import kotlinx.coroutines.flow.first

interface BackupModule : DbModule {

    val backupRepository: BackupRepository

    val backupScheduler: BackupScheduler

    val backupNotifier: BackupNotifier

    val exerciseBackupRepository: ExerciseBackupRepository

    companion object {

        fun create(
            dbModule: DbModule,
            weights: BodyWeightRepository,
            workouts: WorkoutsRepository,
            exerciseCloud: ExerciseCloud,
            backupScheduler: BackupScheduler,
            backupNotifier: BackupNotifier,
        ): BackupModule = object : BackupModule, DbModule by dbModule {
            override val backupScheduler: BackupScheduler = backupScheduler
            override val backupNotifier: BackupNotifier = backupNotifier
            override val exerciseBackupRepository: ExerciseBackupRepository =
                ExerciseBackupRepositoryImpl(
                    exerciseDao = dbModule.bybonDb.exerciseDao(),
                    syncDao = dbModule.bybonDb.exerciseSyncDao(),
                    cloud = exerciseCloud,
                    seedCatalog = { workouts.exercises().first() },
                )
            override val backupRepository: BackupRepository = BackupRepositoryImpl(
                weights = weights,
                exercises = exerciseBackupRepository,
            )
        }
    }
}
