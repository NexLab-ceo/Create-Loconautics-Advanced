package com.nexlab.loconauticsadvanced.railway.interlocking;

import com.nexlab.loconauticsadvanced.railway.integration.CreateRailwayGraphSnapshotReader;
import com.nexlab.loconauticsadvanced.railway.electric.ElectrifiedRouteGuard;
import com.nexlab.loconauticsadvanced.railway.electric.RailwayElectricalRuntime;
import com.nexlab.loconauticsadvanced.railway.dispatch.ElectrifiedDispatchService;
import com.nexlab.loconauticsadvanced.railway.integration.LoconauticsTrainSnapshotReader;
import net.minecraft.server.MinecraftServer;

import java.util.Optional;

/** Server-authoritative singleton for railway interlocking state. */
public final class InterlockingRuntime {
    private static final long SNAPSHOT_INTERVAL_TICKS = 5;
    private static final long GRAPH_SNAPSHOT_INTERVAL_TICKS = 20;
    private static final RouteReservationManager RESERVATIONS = new RouteReservationManager();
    private static final TrainOccupancyService OCCUPANCY = new TrainOccupancyService(RESERVATIONS, 20);
    private static final ElectrifiedDispatchService DISPATCH =
            new ElectrifiedDispatchService(new com.nexlab.loconauticsadvanced.railway.electric.ElectrifiedRouteGuard());
    static {
        OCCUPANCY.setTrainRemovalListener(DISPATCH::releaseTrainPower);
    }

    private static volatile CreateRailwayGraphSnapshotReader.Snapshot latestGraphSnapshot;
    private static volatile RailwayRouteCatalog.Catalog latestRouteCatalog;

    private InterlockingRuntime() {}

    public static RouteReservationManager reservations() {
        return RESERVATIONS;
    }

    public static TrainOccupancyService occupancy() {
        return OCCUPANCY;
    }

    public record RouteRequestResult(TrainOccupancyService.RequestResult occupancyResult,
                                     ElectrifiedDispatchService.Result dispatchResult) {
        public boolean allowed() {
            return occupancyResult == TrainOccupancyService.RequestResult.READY
                    && dispatchResult != null
                    && (dispatchResult.status() == ElectrifiedDispatchService.Status.RESERVED
                    || dispatchResult.status() == ElectrifiedDispatchService.Status.ALREADY_OWNED);
        }
    }

    /** Requests a route only after both occupancy and electrical freshness checks pass. */
    public static RouteRequestResult requestRoute(
            MinecraftServer server, RouteDefinition route, java.util.UUID trainId,
            long requestedPower, boolean electricTraction) {
        long tick = server.overworld().getGameTime();
        if (route == null) {
            return new RouteRequestResult(TrainOccupancyService.RequestResult.UNKNOWN_ROUTE, null);
        }
        RailwayRouteCatalog.Catalog catalog = routeCatalog().orElse(null);
        if (catalog == null || !route.equals(catalog.definitions().get(route.id()))) {
            return new RouteRequestResult(TrainOccupancyService.RequestResult.UNKNOWN_ROUTE, null);
        }
        TrainOccupancyService.RequestResult occupancyResult = OCCUPANCY.validateRouteRequest(trainId, tick);
        if (occupancyResult != TrainOccupancyService.RequestResult.READY) {
            return new RouteRequestResult(occupancyResult, null);
        }
        ElectrifiedRouteGuard.PowerSnapshot power = RailwayElectricalRuntime.latestSnapshot().orElse(null);
        ElectrifiedDispatchService.Result dispatchResult =
                DISPATCH.request(RESERVATIONS, route.id(), trainId, route, power, tick, 20,
                        requestedPower, electricTraction);
        return new RouteRequestResult(occupancyResult, dispatchResult);
    }

    /** Releases both track and electrical reservations when a train clears its route. */
    public static boolean releaseRoute(String routeId, java.util.UUID trainId) {
        return DISPATCH.releaseRoute(RESERVATIONS, routeId, trainId);
    }

    /** Last complete Create graph snapshot; empty until the first successful scan. */
    public static Optional<CreateRailwayGraphSnapshotReader.Snapshot> graphSnapshot() {
        return Optional.ofNullable(latestGraphSnapshot);
    }

    /**
     * Discovers route definitions on demand from the last complete graph snapshot.
     * The catalog is invalidated whenever a newer graph snapshot is published.
     */
    public static synchronized Optional<RailwayRouteCatalog.Catalog> routeCatalog() {
        CreateRailwayGraphSnapshotReader.Snapshot snapshot = latestGraphSnapshot;
        if (snapshot == null) return Optional.empty();
        if (latestRouteCatalog == null) {
            RailwayRouteCatalog.Catalog discovered = RailwayRouteCatalog.discover(snapshot);
            if (!RESERVATIONS.synchronizeRoutes(discovered.definitions().values())) {
                // A topology change invalidated a route still held by a train.
                // Keep all old locks and fail closed until the train clears it.
                return Optional.empty();
            }
            latestRouteCatalog = discovered;
        }
        return Optional.of(latestRouteCatalog);
    }

    public static void serverTick(MinecraftServer server) {
        RailwayElectricalRuntime.serverTick(server);
        long tick = server.overworld().getGameTime();
        if (tick % SNAPSHOT_INTERVAL_TICKS == 0) {
            LoconauticsTrainSnapshotReader.readCompleteSnapshot().ifPresent(snapshot ->
                    OCCUPANCY.publishSnapshot(tick, snapshot));
        }
        if (tick % GRAPH_SNAPSHOT_INTERVAL_TICKS == 0) {
            CreateRailwayGraphSnapshotReader.readSnapshot().ifPresent(snapshot -> {
                synchronized (InterlockingRuntime.class) {
                    latestGraphSnapshot = snapshot;
                    latestRouteCatalog = null;
                }
            });
        }
    }
}
