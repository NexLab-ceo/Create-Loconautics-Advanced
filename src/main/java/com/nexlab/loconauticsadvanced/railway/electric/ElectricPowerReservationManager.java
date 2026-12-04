package com.nexlab.loconauticsadvanced.railway.electric;

import com.nexlab.loconauticsadvanced.railway.interlocking.RouteDefinition;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Atomic per-train electrical capacity reservations. This prevents multiple
 * dispatch requests from all observing the same unreserved power headroom.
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
        if (existing != null) {
            return existing.routeId().equals(route.id())
                    && existing.requestedPower() == requestedPower
                    && existing.sections().equals(route.sections())
                    ? Result.ALREADY_RESERVED
                    : Result.TRAIN_ALREADY_RESERVED;
        }

        for (String section : route.sections()) {
            ElectricPowerNetwork.SectionResult sectionResult = power.snapshot().sections().get(section);
            if (sectionResult == null) {
                return Result.UNKNOWN_SECTION;
            }
            if (sectionResult.state() != ElectricPowerNetwork.SectionState.POWERED) {
                return Result.UNPOWERED_SECTION;
            }

            long available = Math.min(sectionResult.remainingPower(), sectionResult.remainingSupply());
            long alreadyReserved = reservedBySection.getOrDefault(section, 0L);
            if (available < alreadyReserved || available - alreadyReserved < requestedPower) {
                return Result.INSUFFICIENT_POWER;
            }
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
            long remaining = reservedBySection.getOrDefault(section, 0L) - reservation.requestedPower();
            if (remaining <= 0) {
                reservedBySection.remove(section);
            } else {
                reservedBySection.put(section, remaining);
            }
        }
        return true;
    }

    public synchronized Optional<Reservation> reservationFor(UUID trainId) {
        return Optional.ofNullable(byTrain.get(trainId));
    }

    public synchronized long reservedPowerForSection(String sectionId) {
        return reservedBySection.getOrDefault(sectionId, 0L);
    }

    public synchronized void clear() {
        byTrain.clear();
        reservedBySection.clear();
    }

    private static long saturatedAdd(long first, long second) {
        if (second > Long.MAX_VALUE - first) {
            return Long.MAX_VALUE;
        }
        return first + second;
    }
}
