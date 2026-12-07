package com.fitbud.core.data.di

import com.fitbud.core.data.db.BodyMeasurementDao
import com.fitbud.core.data.db.ExerciseCatalogDao
import com.fitbud.core.data.db.FitBudDatabase
import com.fitbud.core.data.db.FitBudDatabaseFactory
import com.fitbud.core.data.db.KnownDeviceDao
import com.fitbud.core.data.db.MetricSampleDao
import com.fitbud.core.data.db.SavedWorkoutPlanDao
import com.fitbud.core.data.db.StrengthLogDao
import com.fitbud.core.data.db.StrengthRoutineDao
import com.fitbud.core.data.db.SyncOutboxDao
import com.fitbud.core.data.db.UserProfileDao
import com.fitbud.core.data.db.WorkoutSessionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
@Suppress("TooManyFunctions")
object DataModule {
    @Provides
    @Singleton
    fun provideDatabase(factory: FitBudDatabaseFactory): FitBudDatabase = factory.create()

    @Provides
    fun provideWorkoutSessionDao(db: FitBudDatabase): WorkoutSessionDao = db.workoutSessionDao()

    @Provides
    fun provideMetricSampleDao(db: FitBudDatabase): MetricSampleDao = db.metricSampleDao()

    @Provides
    fun provideExerciseCatalogDao(db: FitBudDatabase): ExerciseCatalogDao = db.exerciseCatalogDao()

    @Provides
    fun provideStrengthRoutineDao(db: FitBudDatabase): StrengthRoutineDao = db.strengthRoutineDao()

    @Provides
    fun provideSavedWorkoutPlanDao(db: FitBudDatabase): SavedWorkoutPlanDao = db.savedWorkoutPlanDao()

    @Provides
    fun provideStrengthLogDao(db: FitBudDatabase): StrengthLogDao = db.strengthLogDao()

    @Provides
    fun provideUserProfileDao(db: FitBudDatabase): UserProfileDao = db.userProfileDao()

    @Provides
    fun provideSyncOutboxDao(db: FitBudDatabase): SyncOutboxDao = db.syncOutboxDao()

    @Provides
    fun provideKnownDeviceDao(db: FitBudDatabase): KnownDeviceDao = db.knownDeviceDao()

    @Provides
    fun provideBodyMeasurementDao(db: FitBudDatabase): BodyMeasurementDao = db.bodyMeasurementDao()
}
