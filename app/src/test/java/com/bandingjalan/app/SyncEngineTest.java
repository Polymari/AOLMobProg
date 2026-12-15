package com.bandingjalan.app;

import static org.junit.Assert.*;

import com.bandingjalan.app.data.sync.FakeRemoteDataSource;
import com.bandingjalan.app.data.sync.SyncEngine;
import com.bandingjalan.app.data.sync.SyncOutcome;
import com.bandingjalan.app.data.sync.SyncPlan;
import com.bandingjalan.app.data.sync.SyncPlanner;
import com.bandingjalan.app.data.sync.SyncRecord;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class SyncEngineTest {

    @Test
    public void lwwPlannerOrdersParentsFirstAndRespectsTombstones() {
        SyncRecord localGroup = new SyncRecord("trip_group", "g1", 200L, true, false, "{}");
        SyncRecord localCand = new SyncRecord("candidate", "c1", 200L, true, false, "{}");
        SyncRecord remoteNewer = new SyncRecord("trip_group", "g2", 300L, false, false, "{}");
        SyncRecord remoteStaleDeleted = new SyncRecord("place", "p1", 150L, false, false, "{}");
        SyncRecord localTombstone = new SyncRecord("place", "p1", 250L, true, true, "");

        SyncPlan plan = SyncPlanner.plan(
                Arrays.asList(localCand, localGroup),
                Arrays.asList(remoteNewer, remoteStaleDeleted),
                Collections.singletonList(localTombstone)
        );

        assertEquals(2, plan.push.size());
        assertEquals("trip_group", plan.push.get(0).table);
        assertEquals("candidate", plan.push.get(1).table);

        assertEquals(1, plan.apply.size());
        assertEquals("g2", plan.apply.get(0).uuid);
    }

    @Test
    public void syncEngineRoundTripsAgainstFakeRemote() throws Exception {
        FakeRemoteDataSource remote = new FakeRemoteDataSource();
        SyncEngine engine = new SyncEngine(remote);

        SyncRecord dirtyGroup = new SyncRecord("trip_group", "g1", 1000L, true, false, "{\"name\":\"Trip A\"}");
        SyncOutcome out1 = engine.syncOnce("user-1", Collections.singletonList(dirtyGroup), Collections.emptyList(), 0L);

        assertEquals(1, out1.acceptedPushes);
        assertEquals(1, out1.pushedClean.size());
        assertFalse(out1.pushedClean.get(0).dirty);
        assertEquals(1000L, out1.newLastPullAt);
        assertEquals(1, remote.allFor("user-1").size());
    }
}
