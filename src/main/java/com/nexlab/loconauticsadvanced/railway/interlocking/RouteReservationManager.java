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
    private final Map<String, UUID> physicalOccupants = new HashMap<>();
    private final Map<String, Set<String>> sectionReservations = new HashMap<>();

    public synchronized void register(RouteDefinition route) {
        Objects.requireNonNull(route, "route");
        RouteDefinition existing = routes.get(route.id());
        if (existing != null && !existing.equals(route) && routeOwners.containsKey(route.id())) {
            throw new IllegalStateException("Cannot replace a route while it is reserved: " + route.id());
        }
        routes.put(route.id(), route);
    }

    public synchronized void registerAll(Collection<RouteDefinition> definitions) {
        Objects.requireNonNull(definitions, "definitions");
        definitions.forEach(this::register);
    }

    /**
     * Atomically replaces the discovered route catalog. Existing reservations
     * are preserved only when their route definition is unchanged; if a live
     * route disappeared or changed, the entire replacement is rejected.
     */
    public synchronized boolean synchronizeRoutes(Collection<RouteDefinition> definitions) {
        Objects.requireNonNull(definitions, "definitions");
        Map<String, RouteDefinition> next = new HashMap<>();
        for (RouteDefinition route : definitions) {
            Objects.requireNonNull(route, "route");
            if (next.putIfAbsent(route.id(), route) != null) {
                throw new IllegalArgumentException("Duplicate route id: " + route.id());
            }
        }

        for (String reservedRouteId : routeOwners.keySet()) {
            RouteDefinition current = routes.get(reservedRouteId);
            if (!Objects.equals(current, next.get(reservedRouteId))) return false;
        }

        routes.clear();
        routes.putAll(next);
        return true;
    }

    /** Reserves all route sections atomically, or changes nothing. */
    public synchronized Result reserve(String routeId, UUID trainId) {
        Objects.requireNonNull(routeId, "routeId");
        Objects.requireNonNull(trainId, "trainId");
        RouteDefinition route = routes.get(routeId);
        if (route == null) return Result.UNKNOWN_ROUTE;

        UUID currentOwner = routeOwners.get(routeId);
        if (trainId.equals(currentOwner)) return Result.ALREADY_OWNED;
        if (currentOwner != null || isConflictingRouteOwnedByOther(routeId, trainId)) {
            return Result.ROUTE_CONFLICT;
        }

        for (String section : route.sections()) {
            UUID occupant = physicalOccupants.get(section);
            if (occupant != null && !trainId.equals(occupant)) return Result.SECTION_OCCUPIED;
            for (String reservedRoute : sectionReservations.getOrDefault(section, Set.of())) {
                UUID owner = routeOwners.get(reservedRoute);
                if (owner != null && !trainId.equals(owner)) return Result.SECTION_OCCUPIED;
            }
        }

        routeOwners.put(routeId, trainId);
        for (String section : route.sections()) {
            sectionReservations.computeIfAbsent(section, ignored -> new HashSet<>()).add(routeId);
        }
        return Result.RESERVED;
    }

    private boolean isConflictingRouteOwnedByOther(String routeId, UUID trainId) {
        for (Map.Entry<String, RouteDefinition> entry : routes.entrySet()) {
            boolean declaresConflict = entry.getValue().conflicts().contains(routeId);
            boolean routeDeclaresConflict = routes.get(routeId).conflicts().contains(entry.getKey());
            if (!declaresConflict && !routeDeclaresConflict) continue;
            UUID owner = routeOwners.get(entry.getKey());
            if (owner != null && !trainId.equals(owner)) return true;
        }
        return false;
    }

    public synchronized boolean release(String routeId, UUID trainId) {
        Objects.requireNonNull(routeId, "routeId");
        Objects.requireNonNull(trainId, "trainId");
        RouteDefinition route = routes.get(routeId);
        if (route == null || !trainId.equals(routeOwners.get(routeId))) return false;

        routeOwners.remove(routeId);
        for (String section : route.sections()) {
            Set<String> reservations = sectionReservations.get(section);
            if (reservations != null) {
                reservations.remove(routeId);
                if (reservations.isEmpty()) sectionReservations.remove(section);
            }
        }
        return true;
    }

    /**
     * Replaces all physical occupancy from one complete authoritative world
     * scan. Validation finishes before any state is changed.
     */
    public synchronized boolean updateAllTrainOccupancy(Map<UUID, Set<String>> snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        Map<String, UUID> nextOccupants = new HashMap<>();
        for (Map.Entry<UUID, Set<String>> train : snapshot.entrySet()) {
            UUID trainId = Objects.requireNonNull(train.getKey(), "trainId");
            Set<String> sections = Set.copyOf(Objects.requireNonNull(train.getValue(), "sections"));
            for (String section : sections) {
                if (section == null || section.isBlank()) {
                    throw new IllegalArgumentException("Section identifiers cannot be null or blank");
                }
                UUID previous = nextOccupants.putIfAbsent(section, trainId);
                if (previous != null && !previous.equals(trainId)) return false;
                for (String routeId : sectionReservations.getOrDefault(section, Set.of())) {
                    UUID owner = routeOwners.get(routeId);
                    if (owner != null && !owner.equals(trainId)) return false;
                }
            }
        }
        physicalOccupants.clear();
        physicalOccupants.putAll(nextOccupants);
        return true;
    }

    /**
     * Applies one authoritative occupancy snapshot for a single train.
     * Sections omitted are cleared only after all new sections pass checks.
     */
    public synchronized boolean updateTrainOccupancy(UUID trainId, Set<String> occupiedSections) {
        Objects.requireNonNull(trainId, "trainId");
        Objects.requireNonNull(occupiedSections, "occupiedSections");
        Set<String> next = Set.copyOf(occupiedSections);
        if (next.stream().anyMatch(section -> section == null || section.isBlank())) {
            throw new IllegalArgumentException("Section identifiers cannot be null or blank");
        }

        for (String section : next) {
            UUID occupant = physicalOccupants.get(section);
            if (occupant != null && !trainId.equals(occupant)) return false;
            for (String routeId : sectionReservations.getOrDefault(section, Set.of())) {
                UUID owner = routeOwners.get(routeId);
                if (owner != null && !trainId.equals(owner)) return false;
            }
        }

        physicalOccupants.entrySet().removeIf(entry -> trainId.equals(entry.getValue()) && !next.contains(entry.getKey()));
        for (String section : next) physicalOccupants.put(section, trainId);
        return true;
    }

    public synchronized boolean occupySection(String sectionId, UUID trainId) {
        Objects.requireNonNull(sectionId, "sectionId");
        Objects.requireNonNull(trainId, "trainId");
        if (sectionId.isBlank()) throw new IllegalArgumentException("sectionId cannot be blank");
        UUID occupant = physicalOccupants.get(sectionId);
        if (occupant != null && !occupant.equals(trainId)) return false;
        for (String routeId : sectionReservations.getOrDefault(sectionId, Set.of())) {
            UUID owner = routeOwners.get(routeId);
            if (owner != null && !owner.equals(trainId)) return false;
        }
        physicalOccupants.put(sectionId, trainId);
        return true;
    }

    public synchronized void clearSection(String sectionId, UUID trainId) {
        Objects.requireNonNull(sectionId, "sectionId");
        Objects.requireNonNull(trainId, "trainId");
        physicalOccupants.remove(sectionId, trainId);
    }

    public synchronized Optional<UUID> ownerOfRoute(String routeId) {
        return Optional.ofNullable(routeOwners.get(routeId));
    }

    public synchronized Optional<UUID> ownerOfSection(String sectionId) {
        UUID occupant = physicalOccupants.get(sectionId);
        if (occupant != null) return Optional.of(occupant);
        UUID owner = null;
        for (String routeId : sectionReservations.getOrDefault(sectionId, Set.of())) {
            UUID routeOwner = routeOwners.get(routeId);
            if (routeOwner == null) continue;
            if (owner != null && !owner.equals(routeOwner)) return Optional.empty();
            owner = routeOwner;
        }
        return Optional.ofNullable(owner);
    }

    public synchronized void releaseAll(UUID trainId) {
        Objects.requireNonNull(trainId, "trainId");
        Set<String> ownedRoutes = new HashSet<>();
        routeOwners.forEach((route, owner) -> {
            if (trainId.equals(owner)) ownedRoutes.add(route);
        });
        ownedRoutes.forEach(route -> release(route, trainId));
        physicalOccupants.entrySet().removeIf(entry -> trainId.equals(entry.getValue()));
    }

    public synchronized void clear() {
        routeOwners.clear();
        physicalOccupants.clear();
        sectionReservations.clear();
        routes.clear();
    }
}
