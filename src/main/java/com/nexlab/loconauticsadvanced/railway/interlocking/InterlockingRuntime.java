package com.nexlab.loconauticsadvanced.railway.interlocking;

import com.nexlab.loconauticsadvanced.railway.integration.LoconauticsTrainSnapshotReader;\nimport com.nexlab.loconauticsadvanced.railway.integration.CreateRailwayGraphSnapshotReader;\nimport java.util.Optional;
import net.minecraft.server.MinecraftServer;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Server-authoritative singleton for railway interlocking state. */
public final class InterlockingRuntime {
    private static final long SNAPSHOT_INTERVAL_TICKS = 5;\n    private static final long GRAPH_SNAPSHOT_INTERVAL_TICKS = 20;\n    private static volatile CreateRailwayGraphSnapshotReader.Snapshot latestGraphSnapshot;
    private static final RouteReservationManager RESERVATIONS = new RouteReservationManager();
    private static final TrainOccupancyService OCCUPANCY = new TrainOccupancyService(RESERVATIONS, 20);

    private InterlockingRuntime() {}

    public static RouteReservationManager reservations() {
        return RESERVATIONS;
    }

    public static TrainOccupancyService occupancy() {
        return OCCUPANCY;
    }

    public static void serverTick(MinecraftServer server) {
        long tick = server.overworld().getGameTime();
        if (tick % SNAPSHOT_INTERVAL_TICKS != 0) return;

        LoconauticsTrainSnapshotReader.readCompleteSnapshot().ifPresent(snapshot ->
                OCCUPANCY.publishSnapshot(tick, snapshot));
    }
}
