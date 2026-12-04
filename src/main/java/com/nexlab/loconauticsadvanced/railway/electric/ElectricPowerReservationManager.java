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

    public record Reservation(String routeId, Set<String> sections, long requestedPower) {
        public Reservation {
            Objects.requireNonNull(routeId, "routeId");
            sections = Set.copyOf(Objects.requireNonNull(sections, "sections"));
            if (routeId.isBlank() || requestedPower < 0) {
                throw new IllegalArgumentException("Invalid electrical reservation");
            }
        }
    }

    private final Map<UUID, Reservation> byTrain = new HashMap<>();
    private final Map<String, Long> reservedBySection = new HashMap<>();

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
        if (existing != null && !(existing.routeId().equals(route.id())
                && existing.requestedPower() == requestedPower
                && existing.sections().equals(route.sections()))) {
            return Result.TRAIN_ALREADY_RESERVED;
        }

        // Re-map all other active reservations through the current topology.
        // If a previously reserved section vanished, block dispatch until the
        // old reservation is explicitly released.
        Map<String, Long> reservedByCurrentComponent = new HashMap<>();
        for (Map.Entry<UUID, Reservation> entry : byTrain.entrySet()) {
            if (entry.getKey().equals(trainId)) continue;
            Reservation reservation = entry.getValue();
            Set<String> components = new HashSet<>();
            for (String reservedSection : reservation.sections()) {
                ElectricPowerNetwork.SectionResult current = power.snapshot().sections().get(reservedSection);
                if (current == null || current.componentId() == null || current.componentId().isBlank()) {
                    return Result.STALE_POWER_DATA;
                }
                components.add(current.componentId());
            }
            for (String component : components) {
                reservedByCurrentComponent.merge(component, reservation.requestedPower(),
                        ElectricPowerReservationManager::saturatedAdd);
            }
        }

        Set<String> requestedComponents = new HashSet<>();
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

            long sectionReservations = reservedBySection.getOrDefault(section, 0L);
            if (existing != null && existing.sections().contains(section)) {
                sectionReservations -= existing.requestedPower();
            }
            if (sectionReservations < 0) {
                return Result.STALE_POWER_DATA;
            }
            long sectionHeadroom = sectionResult.remainingPower() - sectionReservations;
            if (sectionHeadroom < requestedPower) {
                return Result.INSUFFICIENT_POWER;
            }

            String component = sectionResult.componentId();
            requestedComponents.add(component);
            componentHeadroom.merge(component, sectionResult.remainingSupply(), Math::min);
        }

        for (String component : requestedComponents) {
            long componentHeadroomAfterReservations = componentHeadroom.get(component)
                    - reservedByCurrentComponent.getOrDefault(component, 0L);
            if (componentHeadroomAfterReservations < requestedPower) {
                return Result.INSUFFICIENT_POWER;
            }
        }

        if (existing != null) {
            return Result.ALREADY_RESERVED;
        }

        Reservation reservation = new Reservation(route.id(), route.sections(), requestedPower);
        byTrain.put(trainId, reservation);
        for (String section : route.sections()) {
            reservedBySection.merge(section, requestedPower, ElectricPowerReservationManager::saturatedAdd);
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
        return true;
    }

    public synchronized Optional<Reservation> reservationFor(UUID trainId) {
        return Optional.ofNullable(byTrain.get(trainId));
    }

    public synchronized long reservedPowerForSection(String sectionId) {
        return reservedBySection.getOrDefault(sectionId, 0L);
    }

    public synchronized long reservedPowerForComponent(
            String componentId, ElectrifiedRouteGuard.PowerSnapshot power) {
        long total = 0;
        for (Reservation reservation : byTrain.values()) {
            Set<String> components = new HashSet<>();
            for (String section : reservation.sections()) {
                ElectricPowerNetwork.SectionResult result = power.snapshot().sections().get(section);
                if (result != null && result.componentId() != null) {
                    components.add(result.componentId());
                }
            }
            if (components.contains(componentId)) {
                total = saturatedAdd(total, reservation.requestedPower());
            }
        }
        return total;
    }

    public synchronized void clear() {
        byTrain.clear();
        reservedBySection.clear();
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
