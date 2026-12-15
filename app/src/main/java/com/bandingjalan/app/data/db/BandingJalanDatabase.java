package com.bandingjalan.app.data.db;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(
        entities = {
                HomeOriginEntity.class,
                VehicleProfileEntity.class,
                TripGroupEntity.class,
                CandidateEntity.class,
                PlaceEntity.class,
                BudgetItemEntity.class,
                WeatherSnapshotEntity.class,
                DecisionEntity.class,
                TombstoneEntity.class
        },
        version = 2,
        exportSchema = false
)
public abstract class BandingJalanDatabase extends RoomDatabase {
    public abstract HomeOriginDao homeOriginDao();
    public abstract VehicleProfileDao vehicleProfileDao();
    public abstract TripGroupDao tripGroupDao();
    public abstract CandidateDao candidateDao();
    public abstract PlaceDao placeDao();
    public abstract BudgetItemDao budgetItemDao();
    public abstract WeatherSnapshotDao weatherSnapshotDao();
    public abstract DecisionDao decisionDao();
    public abstract TombstoneDao tombstoneDao();

    @NonNull
    public static BandingJalanDatabase create(@NonNull Context context) {
        return Room.databaseBuilder(
                        context.getApplicationContext(),
                        BandingJalanDatabase.class,
                        "bandingjalan.db"
                )
                .addMigrations(Migrations.MIGRATION_1_2)
                .build();
    }
}
