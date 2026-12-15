package com.bandingjalan.app.data.db;

import android.database.Cursor;

import androidx.annotation.NonNull;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteStatement;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Additive Room v1 -> v2 migration with UUID & updatedAt backfill. */
public final class Migrations {

    private Migrations() {}

    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            long now = System.currentTimeMillis();

            db.execSQL("ALTER TABLE `home_origin` ADD COLUMN `userId` TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE `home_origin` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE `home_origin` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE `vehicle_profile` ADD COLUMN `userId` TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE `vehicle_profile` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE `vehicle_profile` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1");

            db.execSQL("ALTER TABLE `trip_group` ADD COLUMN `uuid` TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE `trip_group` ADD COLUMN `userId` TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE `trip_group` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE `trip_group` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1");

            db.execSQL("ALTER TABLE `candidate` ADD COLUMN `uuid` TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE `candidate` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE `candidate` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE `place` ADD COLUMN `uuid` TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE `place` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE `place` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE `budget_item` ADD COLUMN `uuid` TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE `budget_item` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE `budget_item` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1");

            db.execSQL("ALTER TABLE `weather_snapshot` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE `weather_snapshot` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE `decision` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE `decision` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1");

            db.execSQL("CREATE TABLE IF NOT EXISTS `tombstone` (`uuid` TEXT NOT NULL, "
                    + "`entityTable` TEXT NOT NULL, `deletedAt` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`uuid`, `entityTable`))");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_tombstone_deletedAt` ON `tombstone` (`deletedAt`)");

            db.execSQL("UPDATE `home_origin` SET `updatedAt` = " + now);
            db.execSQL("UPDATE `vehicle_profile` SET `updatedAt` = " + now);
            db.execSQL("UPDATE `trip_group` SET `updatedAt` = `createdAt`");
            db.execSQL("UPDATE `candidate` SET `updatedAt` = `createdAt`");
            db.execSQL("UPDATE `place` SET `updatedAt` = "
                    + "(SELECT `createdAt` FROM `candidate` WHERE `candidate`.`id` = `place`.`candidateId`)");
            db.execSQL("UPDATE `budget_item` SET `updatedAt` = "
                    + "(SELECT `createdAt` FROM `candidate` WHERE `candidate`.`id` = `budget_item`.`candidateId`)");
            db.execSQL("UPDATE `weather_snapshot` SET `updatedAt` = `fetchedAt`");
            db.execSQL("UPDATE `decision` SET `updatedAt` = `createdAt`");

            backfillUuids(db, "trip_group");
            backfillUuids(db, "candidate");
            backfillUuids(db, "place");
            backfillUuids(db, "budget_item");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_trip_group_uuid` ON `trip_group` (`uuid`)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_candidate_uuid` ON `candidate` (`uuid`)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_place_uuid` ON `place` (`uuid`)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_budget_item_uuid` ON `budget_item` (`uuid`)");
        }

        private void backfillUuids(@NonNull SupportSQLiteDatabase db, @NonNull String table) {
            List<Long> ids = new ArrayList<>();
            try (Cursor cursor = db.query("SELECT `id` FROM `" + table + "`")) {
                while (cursor.moveToNext()) {
                    ids.add(cursor.getLong(0));
                }
            }
            SupportSQLiteStatement statement = db.compileStatement("UPDATE `" + table + "` SET `uuid` = ? WHERE `id` = ?");
            try {
                for (long id : ids) {
                    statement.bindString(1, UUID.randomUUID().toString());
                    statement.bindLong(2, id);
                    statement.executeUpdateDelete();
                    statement.clearBindings();
                }
            } finally {
                try {
                    statement.close();
                } catch (java.io.IOException ignored) {
                }
            }
        }
    };
}
