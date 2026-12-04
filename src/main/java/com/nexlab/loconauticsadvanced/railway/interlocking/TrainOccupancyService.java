package com.nexlab.loconauticsadvanced.railway.interlocking;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.HashMap;
import java.util.HashSet;
import java.util.function.Consumer;

/**
 * Server-side freshness gate for train occupancy. A failed or delayed scan
 * never clears locks: route requests fail closed until a fresh full snapshot
 * is published.
 */
public final class TrainOccupancyService {
    public enum RequestResult {
        READY, RESERVED, ALREADY_OWNED, UNKNOWN_ROUTE, ROUTE_CONFLICT, SECTION_OCCUPIED,
        OCCUPANCY_STALE, TRAIN_NOT_PRESENT
    }

    private final RouteReservationManager reservations;
    private final long maximumSnapshotAgeTicks;
    private long lastSnapshotTick = Long.MIN_VALUE;
    private Set<UUID> knownTrains = Set.of();
    private Consumer<UUID> trainRemovalListener = ignored -> { };

    public TrainOccupancyService(RouteReservationManager reservations, long maximumSnapshotAgeTicks) {
        this.reservations = Objects.requireNonNull(reservations, "reservations");
        if (maximumSnapshotAgeTicks < 1) throw new IllegalArgumentException("maximumSnapshotAgeTicks must be positive");
        this.maximumSnapshotAgeTicks = maximumSnapshotAgeTicks;
    }

    /**
     * Publishes a complete registry scan. The tick must increase monotonically;
     * partial scans must never be passed here.
     */
    public synchronized boolean publishSnapshot(long serverTick, Map<UUID, Set<String>> trainSections) {
        Objects.requireNonNull(trainSections, "trainSections");
        if (serverTick < 0 || serverTick <= lastSnapshotTick) return false;
        if (!isStructurallyValid(trainSections)) return false;

        Set<UUID> nextTrains = Set.copyOf(trainSections.keySet());
        Set<UUID> removedTrains = new HashSet<>(knownTrains);
        removedTrains.removeAll(nextTrains);
        if (!removedTrains.isEmpty()) {
            for (UUID removed : removedTrains) {
                reservations.releaseAll(removed);
                trainRemovalListener.accept(removed);
            }
            Set<UUID> remainingKnown = new HashSet<>(knownTrains);
            remainingKnown.removeAll(removedTrains);
            knownTrains = Set.copyOf(remainingKnown);
        }

        if (!reservations.updateAllTrainOccupancy(trainSections)) return false;
        knownTrains = nextTrains;
        lastSnapshotTick = serverTick;
        return true;
    }

    public synchronized boolean hasFreshSnapshot(long serverTick) {
        return lastSnapshotTick != Long.MIN_VALUE
                && serverTick >= lastSnapshotTick
                && serverTick - lastSnapshotTick <= maximumSnapshotAgeTicks;
    }

    public synchronized RequestResult validateRouteRequest(UUID trainId, long serverTick) {
        if (!hasFreshSnapshot(serverTick)) return RequestResult.OCCUPANCY_STALE;
        if (!knownTrains.contains(Objects.requireNonNull(trainId, "trainId"))) {
            return RequestResult.TRAIN_NOT_PRESENT;
        }
        return RequestResult.READY;
    }

    public synchronized RequestResult requestRoute(String routeId, UUID trainId, long serverTick) {
        RequestResult validation = validateRouteRequest(trainId, serverTick);
        if (validation != RequestResult.READY) return validation;
        return switch (reservations.reserve(routeId, trainId)) {
            case RESERVED -> RequestResult.RESERVED;
            case ALREADY_OWNED -> RequestResult.ALREADY_OWNED;
            case UNKNOWN_ROUTE -> RequestResult.UNKNOWN_ROUTE;
            case ROUTE_CONFLICT -> RequestResult.ROUTE_CONFLICT;
            case SECTION_OCCUPIED -> RequestResult.SECTION_OCCUPIED;
        };
    }

    /** Explicitly call only after the train registry confirms removal/cleanup. */
    public synchronized void clearAfterConfirmedRemoval(UUID trainId) {
        UUID removed = Objects.requireNonNull(trainId, "trainId");
        reservations.releaseAll(removed);
        Set<UUID> remaining = new HashSet<>(knownTrains);
        remaining.remove(removed);
        knownTrains = Set.copyOf(remaining);
        trainRemovalListener.accept(removed);
    }

    public synchronized void setTrainRemovalListener(Consumer<UUID> listener) {
        trainRemovalListener = Objects.requireNonNull(listener, "listener");
    }

    private static boolean isStructurallyValid(Map<UUID, Set<String>> snapshot) {
        Map<String, UUID> sectionOwners = new HashMap<>();
        for (Map.Entry<UUID, Set<String>> entry : snapshot.entrySet()) {
            UUID trainId = entry.getKey();
            Set<String> sections = entry.getValue();
            if (trainId == null || sections == null) return false;
            for (String section : sections) {
                if (section == null || section.isBlank()) return false;
                UUID previous = sectionOwners.putIfAbsent(section, trainId);
                if (previous != null && !previous.equals(trainId)) return false;
            }
        }
        return true;
    }
}
