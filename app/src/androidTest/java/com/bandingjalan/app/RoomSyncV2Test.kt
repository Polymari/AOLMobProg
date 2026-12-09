package com.bandingjalan.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bandingjalan.app.data.db.BandingJalanDatabase
import com.bandingjalan.app.data.db.BudgetItemEntity
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.MIGRATION_1_2
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.SOURCE_PRESET
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.repository.TripGroupRepository
import com.bandingjalan.app.data.sync.SyncClaimer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FA-3 Room v2 (spec §10): additive migration preserves the Phase-2 graph,
 * claim rule stamps legacy rows, per-user scoping isolates accounts, and
 * deletes record tombstones (spec §5.2/§5.4/§5.5).
 */
class RoomSyncV2Test {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun inMemoryDb(): BandingJalanDatabase =
        Room.inMemoryDatabaseBuilder(context, BandingJalanDatabase::class.java)
            .allowMainThreadQueries()
            .addMigrations(MIGRATION_1_2)
            .build()

    /** Exact v1 DDL (pre-FA-3 schema), so MIGRATION_1_2 runs on a real v1 file. */
    private fun createV1Database(file: java.io.File) {
        if (file.exists()) file.delete()
        file.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `home_origin` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `admin1` TEXT, `lat` REAL NOT NULL, `lng` REAL NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `vehicle_profile` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`consumptionKmpl` REAL NOT NULL, `fuelPricePerLiter` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `trip_group` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `peopleCount` INTEGER NOT NULL, `totalBudget` INTEGER NOT NULL, " +
                "`activityTags` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `candidate` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`groupId` INTEGER NOT NULL, `source` TEXT NOT NULL, `name` TEXT NOT NULL, `admin1` TEXT, " +
                "`lat` REAL, `lng` REAL, `distanceM` REAL, `durationS` REAL, `activityTags` TEXT NOT NULL, " +
                "`expectedCrowd` INTEGER, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`groupId`) REFERENCES `trip_group`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_candidate_groupId` ON `candidate` (`groupId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `place` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`candidateId` INTEGER NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, " +
                "`address` TEXT, `lat` REAL, `lng` REAL, `estCost` INTEGER NOT NULL, `source` TEXT NOT NULL, " +
                "`note` TEXT NOT NULL, FOREIGN KEY(`candidateId`) REFERENCES `candidate`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_place_candidateId` ON `place` (`candidateId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `budget_item` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`candidateId` INTEGER NOT NULL, `label` TEXT NOT NULL, `estCost` INTEGER NOT NULL, " +
                "`qty` INTEGER NOT NULL, FOREIGN KEY(`candidateId`) REFERENCES `candidate`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_budget_item_candidateId` ON `budget_item` (`candidateId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `weather_snapshot` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`candidateId` INTEGER NOT NULL, `date` TEXT NOT NULL, `tempMin` REAL, `tempMax` REAL, " +
                "`precipProb` INTEGER, `weatherCode` INTEGER, `fetchedAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`candidateId`) REFERENCES `candidate`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_weather_snapshot_candidateId_date` " +
                "ON `weather_snapshot` (`candidateId`, `date`)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `decision` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`groupId` INTEGER NOT NULL, `candidateId` INTEGER NOT NULL, `plannedDate` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`groupId`) REFERENCES `trip_group`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                "FOREIGN KEY(`candidateId`) REFERENCES `candidate`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_decision_groupId` ON `decision` (`groupId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_decision_candidateId` ON `decision` (`candidateId`)")
        // Seed one Phase-2-shaped graph: group -> candidate -> budget 2x100000 + place 25000.
        db.execSQL(
            "INSERT INTO trip_group (id, name, peopleCount, totalBudget, activityTags, createdAt) " +
                "VALUES (1, 'KeluargaSabtu', 4, 800000, 'kuliner', 1000)"
        )
        db.execSQL(
            "INSERT INTO candidate (id, groupId, source, name, admin1, lat, lng, activityTags, note, createdAt) " +
                "VALUES (1, 1, 'PRESET', 'Kota Bandung', 'Jawa Barat', -6.92222, 107.60694, '', '', 1100)"
        )
        db.execSQL(
            "INSERT INTO budget_item (candidateId, label, estCost, qty) VALUES (1, 'Bensin', 100000, 2)"
        )
        db.execSQL(
            "INSERT INTO place (candidateId, name, category, estCost, source, note) " +
                "VALUES (1, 'Farmhouse Lembang', 'alam', 25000, 'NOMINATIM', '')"
        )
        db.version = 1
        db.close()
    }

    @Test
    fun migration_v1_to_v2_preserves_graph_and_backfills() = runBlocking {
        val file = context.getDatabasePath("migtest-v1.db")
        createV1Database(file)
        val db = Room.databaseBuilder(context, BandingJalanDatabase::class.java, file.absolutePath)
            .allowMainThreadQueries()
            .addMigrations(MIGRATION_1_2)
            .build()
        try {
            val group = db.tripGroupDao().getByIdOnce(1)
            assertTrue("group preserved", group != null)
            group!!
            assertEquals("KeluargaSabtu", group.name)
            assertTrue("uuid backfilled", group.uuid.isNotBlank())
            assertEquals("legacy userId", "", group.userId)
            assertEquals("updatedAt backfilled from createdAt", 1000L, group.updatedAt)
            assertEquals(1, group.dirty)

            val candidate = db.candidateDao().getByIdOnce(1)!!
            assertTrue(candidate.uuid.isNotBlank())
            assertTrue(candidate.uuid != group.uuid)
            assertEquals(1100L, candidate.updatedAt)

            assertEquals(200_000L, db.budgetItemDao().costSumOnce(1))
            assertEquals(25_000L, db.placeDao().costSumOnce(1))
            val budget = db.budgetItemDao().getForCandidateOnce(1).single()
            assertTrue(budget.uuid.isNotBlank())
            val place = db.placeDao().getForCandidateOnce(1).single()
            assertTrue(place.uuid.isNotBlank())

            assertTrue("tombstone table exists & empty", db.tombstoneDao().getAllOnce().isEmpty())
        } finally {
            db.close()
            file.delete()
        }
    }

    @Test
    fun claim_scoping_and_tombstone_delete() = runBlocking {
        val db = inMemoryDb()
        try {
            // Legacy (pre-login) graph with user_id=''.
            val groupId = db.tripGroupDao().insert(
                TripGroupEntity(
                    name = "Legacy", peopleCount = 2, totalBudget = 500_000,
                    createdAt = 1000L, updatedAt = 1000L, dirty = 1,
                )
            )
            val candidateId = db.candidateDao().insert(
                CandidateEntity(
                    groupId = groupId, source = SOURCE_PRESET, name = "Kota Bandung",
                    createdAt = 1100L, updatedAt = 1100L, dirty = 1,
                )
            )
            val placeId = db.placeDao().insert(
                PlaceEntity(
                    candidateId = candidateId, name = "Farmhouse Lembang", category = "alam",
                    estCost = 25_000L, updatedAt = 1200L, dirty = 1,
                )
            )
            val budgetId = db.budgetItemDao().insert(
                BudgetItemEntity(
                    candidateId = candidateId, label = "Bensin", estCost = 100_000L, qty = 1,
                    updatedAt = 1200L, dirty = 1,
                )
            )
            val groupUuid = db.tripGroupDao().getByIdOnce(groupId)!!.uuid
            val candidateUuid = db.candidateDao().getByIdOnce(candidateId)!!.uuid
            val placeUuid = db.placeDao().getForCandidateOnce(candidateId).single().uuid
            val budgetUuid = db.budgetItemDao().getForCandidateOnce(candidateId).single().uuid

            // Claim by first signed-in user.
            val claimed = SyncClaimer(db).claimLegacyRows("user-a")
            assertTrue("claim touched rows", claimed >= 4)
            val claimedGroup = db.tripGroupDao().getByIdOnce(groupId)!!
            assertEquals("user-a", claimedGroup.userId)
            assertEquals(1, claimedGroup.dirty)
            val claimedCandidate = db.candidateDao().getByIdOnce(candidateId)!!
            assertEquals("child marked dirty", 1, claimedCandidate.dirty)
            assertTrue("child updatedAt bumped", claimedCandidate.updatedAt >= claimedGroup.updatedAt)

            // Blank user is a no-op.
            assertEquals(0, SyncClaimer(db).claimLegacyRows(""))

            // Scoping: user-a sees the group, user-b does not.
            val repoA = TripGroupRepository(db.tripGroupDao()) { "user-a" }
            val repoB = TripGroupRepository(db.tripGroupDao()) { "user-b" }
            assertEquals(1, repoA.observeGroups().first().size)
            assertTrue("user-b sees nothing", repoB.observeGroups().first().isEmpty())
            assertEquals(groupId, repoA.groupOnce(groupId)?.id)
            assertEquals(null, repoB.groupOnce(groupId))

            // Delete by owner records tombstones for the whole synced graph.
            repoA.delete(groupId)
            assertEquals(null, db.tripGroupDao().getByIdOnce(groupId))
            assertTrue(db.candidateDao().getForGroupOnce(groupId).isEmpty())
            val tombstoned = db.tombstoneDao().getAllOnce().map { it.uuid }.toSet()
            assertTrue("group tombstone", groupUuid in tombstoned)
            assertTrue("candidate tombstone", candidateUuid in tombstoned)
            assertTrue("place tombstone", placeUuid in tombstoned)
            assertTrue("budget tombstone", budgetUuid in tombstoned)
        } finally {
            db.close()
        }
    }
}
