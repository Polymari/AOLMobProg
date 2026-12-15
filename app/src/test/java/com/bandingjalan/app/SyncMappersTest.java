package com.bandingjalan.app;

import static org.junit.Assert.*;

import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.data.sync.SyncMappers;
import com.bandingjalan.app.data.sync.SyncRecord;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.util.Map;

public class SyncMappersTest {

    @Test
    public void isoUtcRoundTripPreservesMillis() {
        long ts = 1765281600123L;
        String iso = SyncMappers.epochMsToIso(ts);
        assertTrue(iso.endsWith("Z"));
        assertEquals(ts, SyncMappers.isoToEpochMs(iso));

        // PostgREST microsecond format with +00:00
        long parsedMicros = SyncMappers.isoToEpochMs("2026-12-09T12:00:00.456789+00:00");
        assertTrue(parsedMicros > 0L);
        assertEquals(456L, parsedMicros % 1000L);
    }

    @Test
    public void groupRecordAndCloudRowMappingStayConsistent() {
        TripGroupEntity g = new TripGroupEntity(
                1L, "Weekend Bandung", 4, 2_000_000L, "alam,kuliner",
                1765000000000L, "uuid-g1", "user-1", 1765000005000L, 1
        );
        SyncRecord rec = SyncMappers.groupRecord(g);
        assertEquals("trip_group", rec.table);
        assertEquals("uuid-g1", rec.uuid);
        assertTrue(rec.dirty);

        Map<String, Object> parsed = SyncMappers.parsePayload(rec);
        assertEquals("Weekend Bandung", SyncMappers.pStr(parsed, "name"));
        assertEquals(Integer.valueOf(4), SyncMappers.pInt(parsed, "people_count"));
        assertEquals(Long.valueOf(2_000_000L), SyncMappers.pLong(parsed, "total_budget"));

        JsonObject cloudRow = JsonParser.parseString(rec.payload).getAsJsonObject();
        SyncRecord fromCloud = SyncMappers.recordFromCloudRow("trip_group", cloudRow);
        assertEquals("uuid-g1", fromCloud.uuid);
        assertEquals(1765000005000L, fromCloud.updatedAt);
    }
}
