package com.fitbud.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        WorkoutSessionEntity::class,
        MetricSampleEntity::class,
        WorkoutSegmentEntity::class,
        ExerciseDefinitionEntity::class,
        RoutineFolderEntity::class,
        StrengthRoutineEntity::class,
        SavedWorkoutPlanEntity::class,
        StrengthSetLogEntity::class,
        UserPhysiologyProfileEntity::class,
        SyncOutboxEntity::class,
        KnownDeviceEntity::class,
        BodyMeasurementEntryEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class FitBudDatabase : RoomDatabase() {
    abstract fun workoutSessionDao(): WorkoutSessionDao

    abstract fun metricSampleDao(): MetricSampleDao

    abstract fun exerciseCatalogDao(): ExerciseCatalogDao

    abstract fun strengthRoutineDao(): StrengthRoutineDao

    abstract fun savedWorkoutPlanDao(): SavedWorkoutPlanDao

    abstract fun strengthLogDao(): StrengthLogDao

    abstract fun userProfileDao(): UserProfileDao

    abstract fun syncOutboxDao(): SyncOutboxDao

    abstract fun knownDeviceDao(): KnownDeviceDao

    abstract fun bodyMeasurementDao(): BodyMeasurementDao
}
