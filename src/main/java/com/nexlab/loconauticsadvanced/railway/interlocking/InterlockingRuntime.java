package com.nexlab.loconauticsadvanced.railway.interlocking;

import com.nexlab.loconauticsadvanced.railway.integration.CreateRailwayGraphSnapshotReader;
import com.nexlab.loconauticsadvanced.railway.integration.LoconauticsTrainSnapshotReader;
import net.minecraft.server.MinecraftServer;

import java.util.Optional;

/** Server-authoritative singleton for railway interlocking state. */
public final class InterlockingRuntime {
    private static final long SNAPSHOT_INTERVAL_TICKS = 5;
    private static final long GRAPH_SNAPSHOT_INTERVAL_TICKS = 20;
    private static final RouteReservationManager RESERVATIONS = new RouteReservationManager();
    private static final TrainOccupancyService OCCUPANCY = new TrainOccupancyService(RESERVATIONS, 20);
    private static volatile CreateRailwayGraphSnapshotReader.Snapshot latestGraphSnapshot;

    private InterlockingRuntime() {}

    public static RouteReservationManager reservations() {
        return RESERVATIONS;
    }

    public static TrainOccupancyService occupancy() {
        return OCCUPANCY;
    }

    /** Last complete Create graph snapshot; empty until the first successful scan. */
    public static Optional<CreateRailwayGraphSnapshotReader.Snapshot> graphSnapshot() {
        return Optional.ofNullable(latestGraphSnapshot);
    }

    public static void serverTick(MinecraftServer server) {
        long tick = server.overworld().getGameTime();
        if (tick % SNAPSHOT_INTERVAL_TICKS == 0) {
            LoconauticsTrainSnapshotReader.readCompleteSnapshot().ifPresent(snapshot ->
                    OCCUPANCY.publishSnapshot(tick, snapshot));
        }
        if (tick % GRAPH_SNAPSHOT_INTERVAL_TICKS == 0) {
            CreateRailwayGraphSnapshotReader.readSnapshot().ifPresent(snapshot ->
                    latestGraphSnapshot = snapshot);
        }
    }
}
