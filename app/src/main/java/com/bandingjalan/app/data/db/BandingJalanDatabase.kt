package com.bandingjalan.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Local SQLite source of truth (TechSpec §4 schema v1; FullApp spec §5.2 FA-3
 * adds v2 sync columns via [MIGRATION_1_2]).
 * exportSchema stays false until the schema is frozen for the final demo;
 * destructive fallback is intentionally NOT enabled.
 */
@Database(
    entities = [
        HomeOriginEntity::class,
        VehicleProfileEntity::class,
        TripGroupEntity::class,
        CandidateEntity::class,
        PlaceEntity::class,
        BudgetItemEntity::class,
        WeatherSnapshotEntity::class,
        DecisionEntity::class,
        TombstoneEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class BandingJalanDatabase : RoomDatabase() {
    abstract fun homeOriginDao(): HomeOriginDao
    abstract fun vehicleProfileDao(): VehicleProfileDao
    abstract fun tripGroupDao(): TripGroupDao
    abstract fun candidateDao(): CandidateDao
    abstract fun placeDao(): PlaceDao
    abstract fun budgetItemDao(): BudgetItemDao
    abstract fun weatherSnapshotDao(): WeatherSnapshotDao
    abstract fun decisionDao(): DecisionDao
    abstract fun tombstoneDao(): TombstoneDao
}
