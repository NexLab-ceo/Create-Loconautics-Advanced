package com.nexlab.loconauticsadvanced.railway.interlocking;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Atomic route reservation core. It is independent of Minecraft so safety
 * invariants can be tested without launching a game.
 */
public final class RouteReservationManager {
    public enum Result { RESERVED, ALREADY_OWNED, UNKNOWN_ROUTE, ROUTE_CONFLICT, SECTION_OCCUPIED }

    private final Map<String, RouteDefinition> routes = new HashMap<>();
    private final Map<String, UUID> routeOwners = new HashMap<>();
    private final Map<String, UUID> sectionOwners = new HashMap<>();

    public synchronized void register(RouteDefinition route) {
        Objects.requireNonNull(route, "route");
        routes.put(route.id(), route);
    }

    public synchronized void registerAll(Collection<RouteDefinition> definitions) {
        Objects.requireNonNull(definitions, "definitions");
        definitions.forEach(this::register);
    }

    /** Reserves all route sections atomically, or changes nothing. */
    public synchronized Result reserve(String routeId, UUID trainId) {
        Objects.requireNonNull(routeId, "routeId");
        Objects.requireNonNull(trainId, "trainId");
        RouteDefinition route = routes.get(routeId);
        if (route == null) return Result.UNKNOWN_ROUTE;

        UUID currentOwner = routeOwners.get(routeId);
        if (trainId.equals(currentOwner)) return Result.ALREADY_OWNED;
        if (currentOwner != null) return Result.ROUTE_CONFLICT;

        for (String conflictId : route.conflicts()) {
            UUID owner = routeOwners.get(conflictId);
            if (owner != null && !trainId.equals(owner)) return Result.ROUTE_CONFLICT;
        }
        for (String section : route.sections()) {
            UUID owner = sectionOwners.get(section);
            if (owner != null && !trainId.equals(owner)) return Result.SECTION_OCCUPIED;
        }

        routeOwners.put(routeId, trainId);
        route.sections().forEach(section -> sectionOwners.put(section, trainId));
        return Result.RESERVED;
    }

    public synchronized boolean release(String routeId, UUID trainId) {
        Objects.requireNonNull(routeId, "routeId");
        Objects.requireNonNull(trainId, "trainId");
        RouteDefinition route = routes.get(routeId);
        if (route == null || !trainId.equals(routeOwners.get(routeId))) return false;
        routeOwners.remove(routeId);
        route.sections().forEach(section -> sectionOwners.remove(section, trainId));
        return true;
    }

    /** Marks a detected physical occupancy, failing if another train owns it. */
    public synchronized boolean occupySection(String sectionId, UUID trainId) {
        Objects.requireNonNull(sectionId, "sectionId");
        Objects.requireNonNull(trainId, "trainId");
        UUID owner = sectionOwners.get(sectionId);
        if (owner != null && !owner.equals(trainId)) return false;
        sectionOwners.put(sectionId, trainId);
        return true;
    }

    public synchronized void clearSection(String sectionId, UUID trainId) {
        Objects.requireNonNull(sectionId, "sectionId");
        Objects.requireNonNull(trainId, "trainId");
        sectionOwners.remove(sectionId, trainId);
    }

    public synchronized Optional<UUID> ownerOfRoute(String routeId) {
        return Optional.ofNullable(routeOwners.get(routeId));
    }

    public synchronized Optional<UUID> ownerOfSection(String sectionId) {
        return Optional.ofNullable(sectionOwners.get(sectionId));
    }

    public synchronized void releaseAll(UUID trainId) {
        Objects.requireNonNull(trainId, "trainId");
        Set<String> ownedRoutes = new HashSet<>();
        routeOwners.forEach((route, owner) -> {
            if (trainId.equals(owner)) ownedRoutes.add(route);
        });
        ownedRoutes.forEach(route -> release(route, trainId));
        sectionOwners.entrySet().removeIf(entry -> trainId.equals(entry.getValue()));
    }

    public synchronized void clear() {
        routeOwners.clear();
        sectionOwners.clear();
        routes.clear();
    }
}
