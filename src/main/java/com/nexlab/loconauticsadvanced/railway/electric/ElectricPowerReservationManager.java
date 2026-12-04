package com.nexlab.loconauticsadvanced.railway.electric;

import com.nexlab.loconauticsadvanced.railway.interlocking.RouteDefinition;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Atomic per-train electrical capacity reservations. Both component-wide
 * supply and per-section transfer capacity are reserved to prevent concurrent
 * dispatch requests from overbooking a shared electrical network.
 */
public final class ElectricPowerReservationManager {
    public enum Result {
        RESERVED,
        ALREADY_RESERVED,
        TRAIN_ALREADY_RESERVED,
        UNKNOWN_SECTION,
        UNPOWERED_SECTION,
        INSUFFICIENT_POWER,
        STALE_POWER_DATA
    }

    public record Reservation(String routeId, Set<String> sections,
                              Set<String> components, long requestedPower) {
        public Reservation {
            Objects.requireNonNull(routeId, "routeId");
            sections = Set.copyOf(Objects.requireNonNull(sections, "sections"));
            components = Set.copyOf(Objects.requireNonNull(components, "components"));
            if (routeId.isBlank() || requestedPower < 0) {
                throw new IllegalArgumentException("Invalid electrical reservation");
            }
        }
    }

    private final Map<UUID, Reservation> byTrain = new HashMap<>();
    private final Map<String, Long> reservedBySection = new HashMap<>();
    private final Map<String, Long> reservedByComponent = new HashMap<>();

    public synchronized Result reserve(RouteDefinition route, UUID trainId, long requestedPower,
                                       ElectrifiedRouteGuard.PowerSnapshot power,
                                       long currentTick, long maxAgeTicks) {
        Objects.requireNonNull(route, "route");
        Objects.requireNonNull(trainId, "trainId");
        if (requestedPower < 0) {
            throw new IllegalArgumentException("requestedPower cannot be negative");
        }
        if (power == null || currentTick < 0 || maxAgeTicks < 0
                || power.sampledAtTick() > currentTick
                || currentTick - power.sampledAtTick() > maxAgeTicks) {
            return Result.STALE_POWER_DATA;
        }

        Reservation existing = byTrain.get(trainId);
        if (existing != null) {
            return existing.routeId().equals(route.id())
                    && existing.requestedPower() == requestedPower
                    && existing.sections().equals(route.sections())
                    ? Result.ALREADY_RESERVED
                    : Result.TRAIN_ALREADY_RESERVED;
        }

        Set<String> components = new HashSet<>();
        Map<String, Long> componentHeadroom = new HashMap<>();
        for (String section : route.sections()) {
            ElectricPowerNetwork.SectionResult sectionResult = power.snapshot().sections().get(section);
            if (sectionResult == null) {
                return Result.UNKNOWN_SECTION;
            }
            if (sectionResult.state() != ElectricPowerNetwork.SectionState.POWERED) {
                return Result.UNPOWERED_SECTION;
            }
            if (sectionResult.componentId() == null || sectionResult.componentId().isBlank()) {
                return Result.UNKNOWN_SECTION;
            }

            long sectionHeadroom = sectionResult.remainingPower()
                    - reservedBySection.getOrDefault(section, 0L);
            if (sectionHeadroom < requestedPower) {
                return Result.INSUFFICIENT_POWER;
            }

            String component = sectionResult.componentId();
            components.add(component);
            componentHeadroom.merge(component, sectionResult.remainingSupply(), Math::min);
        }

        for (String component : components) {
            long componentHeadroomAfterReservations = componentHeadroom.get(component)
                    - reservedByComponent.getOrDefault(component, 0L);
            if (componentHeadroomAfterReservations < requestedPower) {
                return Result.INSUFFICIENT_POWER;
            }
        }

        Reservation reservation = new Reservation(route.id(), route.sections(), components, requestedPower);
        byTrain.put(trainId, reservation);
        for (String section : route.sections()) {
            reservedBySection.merge(section, requestedPower, ElectricPowerReservationManager::saturatedAdd);
        }
        for (String component : components) {
            reservedByComponent.merge(component, requestedPower, ElectricPowerReservationManager::saturatedAdd);
        }
        return Result.RESERVED;
    }

    public synchronized boolean release(UUID trainId) {
        Objects.requireNonNull(trainId, "trainId");
        Reservation reservation = byTrain.remove(trainId);
        if (reservation == null) {
            return false;
        }
        for (String section : reservation.sections()) {
            subtractReservation(reservedBySection, section, reservation.requestedPower());
        }
        for (String component : reservation.components()) {
            subtractReservation(reservedByComponent, component, reservation.requestedPower());
        }
        return true;
    }

    public synchronized Optional<Reservation> reservationFor(UUID trainId) {
        return Optional.ofNullable(byTrain.get(trainId));
    }

    public synchronized long reservedPowerForSection(String sectionId) {
        return reservedBySection.getOrDefault(sectionId, 0L);
    }

    public synchronized long reservedPowerForComponent(String componentId) {
        return reservedByComponent.getOrDefault(componentId, 0L);
    }

    public synchronized void clear() {
        byTrain.clear();
        reservedBySection.clear();
        reservedByComponent.clear();
    }

    private static void subtractReservation(Map<String, Long> reservations, String key, long amount) {
        long remaining = reservations.getOrDefault(key, 0L) - amount;
        if (remaining <= 0) {
            reservations.remove(key);
        } else {
            reservations.put(key, remaining);
        }
    }

    private static long saturatedAdd(long first, long second) {
        if (second > Long.MAX_VALUE - first) {
            return Long.MAX_VALUE;
        }
        return first + second;
    }
}
