package com.bandingjalan.app.data.sync

import com.bandingjalan.app.data.db.BudgetItemEntity
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.DecisionEntity
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.TombstoneEntity
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.db.WeatherSnapshotEntity
import com.bandingjalan.app.data.sync.SyncMappers.pLong
import com.bandingjalan.app.data.sync.SyncMappers.pStr
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncMappersTest {

    @Test
    fun isoRoundtripPreservesMillis() {
        val ms = 1_700_000_000_123L
        assertEquals(ms, SyncMappers.isoToEpochMs(SyncMappers.epochMsToIso(ms)))
    }

    @Test
    fun isoParsesPostgrestMicrosecondsAndOffsets() {
        val base = SyncMappers.isoToEpochMs("2026-12-09T12:00:00+00:00")
        val withMicros = SyncMappers.isoToEpochMs("2026-12-09T12:00:00.123456+00:00")
        val withZ = SyncMappers.isoToEpochMs("2026-12-09T12:00:00.123Z")
        assertEquals(123L, withMicros - base)
        assertEquals(123L, withZ - base)
        assertTrue(base > 0L)
    }

    @Test
    fun isoBlankAndInvalidAreZero() {
        assertEquals(0L, SyncMappers.isoToEpochMs(null))
        assertEquals(0L, SyncMappers.isoToEpochMs(""))
        assertEquals(0L, SyncMappers.isoToEpochMs("garbage"))
    }

    @Test
    fun groupPayloadAndRecord() {
        val group = TripGroupEntity(
            name = "Keluarga", peopleCount = 4, totalBudget = 800_000L,
            activityTags = "alam", createdAt = 1_000L,
            uuid = "uuid-g", userId = "u1", updatedAt = 2_000L, dirty = 1,
        )
        val payload = SyncMappers.groupPayload(group)
        assertEquals("Keluarga", payload["name"])
        assertEquals(4, payload["people_count"])
        assertEquals(800_000L, payload["total_budget"])
        assertEquals(SyncMappers.epochMsToIso(1_000L), payload["created_at"])
        assertEquals(SyncMappers.epochMsToIso(2_000L), payload["updated_at"])

        val record = SyncMappers.groupRecord(group)
        assertEquals("trip_group", record.table)
        assertEquals("uuid-g", record.uuid)
        assertEquals(2_000L, record.updatedAt)
        assertTrue(record.dirty)
        assertEquals("Keluarga", SyncMappers.parsePayload(record).pStr("name"))
        assertEquals(800_000L, SyncMappers.parsePayload(record).pLong("total_budget"))
    }

    @Test
    fun candidatePayloadUsesGroupUuidAndTagsKey() {
        val candidate = CandidateEntity(
            groupId = 7L, source = "API", name = "Kota Bandung", admin1 = "Jawa Barat",
            lat = -6.9, lng = 107.6, distanceM = 123_600.0, durationS = 5_580.0,
            activityTags = "alam,kuliner", expectedCrowd = 3, createdAt = 1_100L,
            uuid = "uuid-c", updatedAt = 2_100L, dirty = 1,
        )
        val payload = SyncMappers.candidatePayload(candidate, "uuid-g")
        assertEquals("uuid-g", payload["group_uuid"])
        assertEquals("alam,kuliner", payload["tags"])
        assertEquals(123_600.0, payload["distance_m"])
        assertEquals(3, payload["expected_crowd"])
    }

    @Test
    fun placeAndBudgetPayloadsCarryCandidateUuid() {
        val place = PlaceEntity(
            candidateId = 9L, name = "Farmhouse Lembang", category = "alam",
            estCost = 25_000L, updatedAt = 2_200L, uuid = "uuid-p",
        )
        assertEquals("uuid-c", SyncMappers.placePayload(place, "uuid-c")["candidate_uuid"])
        assertEquals(25_000L, SyncMappers.placePayload(place, "uuid-c")["est_cost"])

        val budget = BudgetItemEntity(
            candidateId = 9L, label = "Bensin (perkiraan)", estCost = 103_000L,
            qty = 1, updatedAt = 2_300L, uuid = "uuid-b",
        )
        val payload = SyncMappers.budgetPayload(budget, "uuid-c")
        assertEquals("uuid-c", payload["candidate_uuid"])
        assertEquals(103_000L, payload["est_cost"])
    }

    @Test
    fun weatherRecordSyntheticKey() {
        val weather = WeatherSnapshotEntity(
            candidateId = 3L, date = "2026-12-13", tempMin = 20.0, tempMax = 28.0,
            precipProb = 80, weatherCode = 61, fetchedAt = 2_400L, updatedAt = 2_400L,
        )
        val record = SyncMappers.weatherRecord(weather, "cand-1")
        assertEquals("weather_snapshot", record.table)
        assertEquals("cand-1#2026-12-13", record.uuid)
        assertEquals("cand-1", SyncMappers.parsePayload(record).pStr("candidate_uuid"))
    }

    @Test
    fun decisionRecordUuidIsGroupUuid() {
        val decision = DecisionEntity(
            groupId = 1L, candidateId = 2L, plannedDate = "2026-12-13",
            createdAt = 2_500L, updatedAt = 2_500L,
        )
        val record = SyncMappers.decisionRecord(decision, "g-1", "c-1")
        assertEquals("g-1", record.uuid)
        assertEquals("2026-12-13", SyncMappers.parsePayload(record).pStr("date"))
        assertEquals("c-1", SyncMappers.parsePayload(record).pStr("candidate_uuid"))
    }

    @Test
    fun tombstoneRecordShape() {
        val record = SyncMappers.tombstoneRecord(TombstoneEntity("u-1", "candidate", 5_000L))
        assertEquals("tombstone", record.table)
        assertEquals("u-1", record.uuid)
        assertEquals(5_000L, record.updatedAt)
        val payload = SyncMappers.parsePayload(record)
        assertEquals("candidate", payload.pStr("entity_table"))
        assertEquals(SyncMappers.epochMsToIso(5_000L), payload.pStr("deleted_at"))
    }

    @Test
    fun recordFromCloudRowDerivesUuids() {
        val weatherRow = JsonParser.parseString(
            """{"candidate_uuid":"cand-9","date":"2026-12-13","temp_max":28.0,"updated_at":"2026-12-09T12:00:00.500+00:00"}""",
        ).asJsonObject
        val weather = SyncMappers.recordFromCloudRow("weather_snapshot", weatherRow)
        assertEquals("cand-9#2026-12-13", weather.uuid)
        assertEquals(SyncMappers.isoToEpochMs("2026-12-09T12:00:00.500+00:00"), weather.updatedAt)

        val decisionRow = JsonParser.parseString(
            """{"group_uuid":"g-9","candidate_uuid":"c-9","date":"2026-12-13","updated_at":"2026-12-09T12:00:00Z"}""",
        ).asJsonObject
        assertEquals("g-9", SyncMappers.recordFromCloudRow("decision", decisionRow).uuid)

        val homeRow = JsonParser.parseString(
            """{"user_id":"user-1","name":"Kota Bogor","updated_at":"2026-12-09T12:00:00Z"}""",
        ).asJsonObject
        assertEquals("user-1", SyncMappers.recordFromCloudRow("home_origin", homeRow).uuid)
    }

    @Test
    fun deletedRecordFromTombstoneRow() {
        val row = JsonParser.parseString(
            """{"uuid":"u-9","entity_table":"place","deleted_at":"2026-12-09T12:00:00.250+00:00"}""",
        ).asJsonObject
        val record = SyncMappers.deletedRecordFromTombstoneRow(row)
        assertEquals("place", record.table)
        assertEquals("u-9", record.uuid)
        assertTrue(record.deleted)
        assertEquals(SyncMappers.isoToEpochMs("2026-12-09T12:00:00.250+00:00"), record.updatedAt)
    }

    @Test
    fun cloudMapsCoverAllRecordTables() {
        for (table in SyncMappers.ALL_RECORD_TABLES) {
            val cloud = SyncMappers.CLOUD_TABLE.getValue(table)
            assertTrue("on_conflict for $cloud", SyncMappers.ON_CONFLICT.containsKey(cloud))
        }
        assertEquals("candidate_uuid,date", SyncMappers.ON_CONFLICT["weather_snapshots"])
        assertEquals("group_uuid", SyncMappers.ON_CONFLICT["decisions"])
    }
}
