package com.bandingjalan.app.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.UUID

/**
 * Room v1 -> v2 migration (FullApp spec §5.2, FA-3 codeable core).
 *
 * Additive only, no destructive fallback: existing Phase-2 rows are preserved
 * verbatim, then backfilled — generated UUIDs on the cloud-keyed graph tables,
 * `updatedAt` from each row's own created/fetched timestamp, and dirty=1 via
 * the column default (nothing is pushed until the first-login claim stamps
 * ownership, §5.2). Unique UUID indexes are created AFTER backfill because
 * ALTER TABLE defaults every existing row to ''.
 *
 * Column names are Room field names verbatim (camelCase), matching v1 style.
 */
val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val now = System.currentTimeMillis()

        // --- preference tables: userId + sync stamps (cloud PK is userId, §4) ---
        db.execSQL("ALTER TABLE `home_origin` ADD COLUMN `userId` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `home_origin` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `home_origin` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `vehicle_profile` ADD COLUMN `userId` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `vehicle_profile` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `vehicle_profile` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1")

        // --- trip_group: uuid + denormalized userId (D-FA5) + sync stamps ---
        db.execSQL("ALTER TABLE `trip_group` ADD COLUMN `uuid` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `trip_group` ADD COLUMN `userId` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `trip_group` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `trip_group` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1")

        // --- candidate / place / budget_item: uuid + sync stamps (children ---
        // inherit ownership through their group, so no userId column here).
        db.execSQL("ALTER TABLE `candidate` ADD COLUMN `uuid` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `candidate` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `candidate` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `place` ADD COLUMN `uuid` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `place` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `place` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `budget_item` ADD COLUMN `uuid` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `budget_item` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `budget_item` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1")

        // --- weather_snapshot / decision: sync stamps only (cloud keys on ---
        // candidate_uuid+date and group_uuid respectively, §4).
        db.execSQL("ALTER TABLE `weather_snapshot` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `weather_snapshot` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `decision` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `decision` ADD COLUMN `dirty` INTEGER NOT NULL DEFAULT 1")

        // --- tombstones (§5.4) ---
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `tombstone` (`uuid` TEXT NOT NULL, " +
                "`entityTable` TEXT NOT NULL, `deletedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`uuid`, `entityTable`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tombstone_deletedAt` ON `tombstone` (`deletedAt`)")

        // --- backfill updatedAt from each row's own timestamps ---
        db.execSQL("UPDATE `home_origin` SET `updatedAt` = $now")
        db.execSQL("UPDATE `vehicle_profile` SET `updatedAt` = $now")
        db.execSQL("UPDATE `trip_group` SET `updatedAt` = `createdAt`")
        db.execSQL("UPDATE `candidate` SET `updatedAt` = `createdAt`")
        db.execSQL(
            "UPDATE `place` SET `updatedAt` = " +
                "(SELECT `createdAt` FROM `candidate` WHERE `candidate`.`id` = `place`.`candidateId`)",
        )
        db.execSQL(
            "UPDATE `budget_item` SET `updatedAt` = " +
                "(SELECT `createdAt` FROM `candidate` WHERE `candidate`.`id` = `budget_item`.`candidateId`)",
        )
        db.execSQL("UPDATE `weather_snapshot` SET `updatedAt` = `fetchedAt`")
        db.execSQL("UPDATE `decision` SET `updatedAt` = `createdAt`")

        // --- backfill generated UUIDs, then enforce uniqueness ---
        backfillUuids(db, "trip_group")
        backfillUuids(db, "candidate")
        backfillUuids(db, "place")
        backfillUuids(db, "budget_item")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_trip_group_uuid` ON `trip_group` (`uuid`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_candidate_uuid` ON `candidate` (`uuid`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_place_uuid` ON `place` (`uuid`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_budget_item_uuid` ON `budget_item` (`uuid`)")
    }

    private fun backfillUuids(db: SupportSQLiteDatabase, table: String) {
        val ids = mutableListOf<Long>()
        db.query("SELECT `id` FROM `$table`").use { cursor ->
            while (cursor.moveToNext()) {
                ids += cursor.getLong(0)
            }
        }
        val statement = db.compileStatement("UPDATE `$table` SET `uuid` = ? WHERE `id` = ?")
        try {
            for (id in ids) {
                statement.bindString(1, UUID.randomUUID().toString())
                statement.bindLong(2, id)
                statement.executeUpdateDelete()
                statement.clearBindings()
            }
        } finally {
            statement.close()
        }
    }
}
