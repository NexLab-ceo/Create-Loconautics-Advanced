package com.nexlab.loconauticsadvanced.railway.electric;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Deterministic, server-authoritative electrical network simulation.
 *
 * This Java-only core models substations, isolated contact sections, feeder
 * links and locomotive demand. Game blocks and Create energy adapters are
 * deliberately kept outside this class.
 */
public final class ElectricPowerNetwork {
    public enum SectionState { POWERED, NO_SUPPLY, VOLTAGE_MISMATCH, ISOLATED }
    public enum LoadState { POWERED, NO_SUPPLY, VOLTAGE_MISMATCH, INSUFFICIENT_POWER, SECTION_LIMIT, ISOLATED }

    public record Section(String id, int voltage, long maxPower, boolean enabled) {
        public Section {
            id = requireId(id, "section id");
            if (voltage <= 0 || maxPower < 0) throw new IllegalArgumentException("Invalid section electrical limits");
        }
    }

    /** A feeder link joins two contact sections; disabled links act as isolators. */
    public record Link(String firstSection, String secondSection, boolean enabled) {
        public Link {
            firstSection = requireId(firstSection, "firstSection");
            secondSection = requireId(secondSection, "secondSection");
            if (firstSection.equals(secondSection)) throw new IllegalArgumentException("A feeder link needs two sections");
        }
    }

    public record Substation(String id, String sectionId, int voltage, long maxPower, boolean enabled) {
        public Substation {
            id = requireId(id, "substation id");
            sectionId = requireId(sectionId, "sectionId");
            if (voltage <= 0 || maxPower < 0) throw new IllegalArgumentException("Invalid substation limits");
        }
    }

    public record TrainLoad(UUID trainId, String sectionId, long requestedPower, int priority) {
        public TrainLoad {
            Objects.requireNonNull(trainId, "trainId");
            sectionId = requireId(sectionId, "sectionId");
            if (requestedPower < 0) throw new IllegalArgumentException("requestedPower cannot be negative");
        }
    }

    /** remainingSupply is component-wide; remainingPower is this section's transfer headroom. */
    public record SectionResult(SectionState state, String componentId, long suppliedPower,
                                long allocatedPower, long remainingPower, long remainingSupply) {}
    public record LoadResult(LoadState state, long allocatedPower, long requestedPower) {}
    public record Snapshot(Map<String, SectionResult> sections, Map<UUID, LoadResult> trainLoads,
                           long availablePower, long allocatedPower) {
        public Snapshot {
            sections = Map.copyOf(sections);
            trainLoads = Map.copyOf(trainLoads);
        }
    }

    public Snapshot evaluate(Collection<Section> sections, Collection<Link> links,
                             Collection<Substation> substations, Collection<TrainLoad> loads) {
        Objects.requireNonNull(sections, "sections");
        Objects.requireNonNull(links, "links");
        Objects.requireNonNull(substations, "substations");
        Objects.requireNonNull(loads, "loads");

        Map<String, Section> byId = new LinkedHashMap<>();
        sections.stream().sorted(Comparator.comparing(Section::id)).forEach(section -> {
            if (byId.putIfAbsent(section.id(), section) != null) {
                throw new IllegalArgumentException("Duplicate section: " + section.id());
            }
        });

        Map<String, Set<String>> adjacency = new HashMap<>();
        byId.keySet().forEach(id -> adjacency.put(id, new HashSet<>()));
        for (Link link : links) {
            requireKnown(byId, link.firstSection());
            requireKnown(byId, link.secondSection());
            if (link.enabled() && byId.get(link.firstSection()).enabled() && byId.get(link.secondSection()).enabled()
                    && byId.get(link.firstSection()).voltage() == byId.get(link.secondSection()).voltage()) {
                adjacency.get(link.firstSection()).add(link.secondSection());
                adjacency.get(link.secondSection()).add(link.firstSection());
            }
        }

        Map<String, List<Substation>> sources = new HashMap<>();
        for (Substation source : substations) {
            requireKnown(byId, source.sectionId());
            if (source.enabled() && byId.get(source.sectionId()).enabled()) {
                sources.computeIfAbsent(source.sectionId(), ignored -> new ArrayList<>()).add(source);
            }
        }

        Map<UUID, TrainLoad> uniqueLoads = new HashMap<>();
        for (TrainLoad load : loads) {
            requireKnown(byId, load.sectionId());
            if (uniqueLoads.putIfAbsent(load.trainId(), load) != null) {
                throw new IllegalArgumentException("Duplicate train load: " + load.trainId());
            }
        }

        Map<String, SectionResult> sectionResults = new HashMap<>();
        Map<UUID, LoadResult> loadResults = new HashMap<>();
        Set<String> visited = new HashSet<>();
        long totalAvailable = 0;
        long totalAllocated = 0;

        for (String root : byId.keySet()) {
            if (!visited.add(root)) continue;
            List<String> component = collectComponent(root, adjacency, visited);
            Set<String> componentIds = Set.copyOf(component);
            List<Substation> componentSources = component.stream()
                    .flatMap(id -> sources.getOrDefault(id, List.of()).stream())
                    .sorted(Comparator.comparing(Substation::id)).toList();
            int componentVoltage = byId.get(root).voltage();
            boolean hasAnySource = !componentSources.isEmpty();
            long capacity = 0;
            for (Substation source : componentSources) {
                if (source.voltage() == componentVoltage) {
                    capacity = saturatedAdd(capacity, source.maxPower());
                }
            }
            boolean hasMatchingSource = capacity > 0;
            boolean hasWrongVoltage = hasAnySource && componentSources.stream()
                    .noneMatch(source -> source.voltage() == componentVoltage);

            List<TrainLoad> componentLoads = uniqueLoads.values().stream()
                    .filter(load -> componentIds.contains(load.sectionId()))
                    .sorted(Comparator.comparingInt(TrainLoad::priority).reversed()
                            .thenComparing(load -> load.trainId().toString())).toList();

            Map<String, Long> sectionRemaining = new HashMap<>();
            for (String id : component) sectionRemaining.put(id, byId.get(id).maxPower());
            long remainingSupply = capacity;
            long componentAllocated = 0;

            for (TrainLoad load : componentLoads) {
                Section section = byId.get(load.sectionId());
                if (!section.enabled()) {
                    loadResults.put(load.trainId(), new LoadResult(LoadState.ISOLATED, 0, load.requestedPower()));
                    continue;
                }
                if (!hasMatchingSource) {
                    LoadState state = hasWrongVoltage ? LoadState.VOLTAGE_MISMATCH : LoadState.NO_SUPPLY;
                    loadResults.put(load.trainId(), new LoadResult(state, 0, load.requestedPower()));
                    continue;
                }
                long localCapacity = sectionRemaining.get(load.sectionId());
                long allocated = Math.min(load.requestedPower(), Math.min(remainingSupply, localCapacity));
                sectionRemaining.put(load.sectionId(), localCapacity - allocated);
                remainingSupply -= allocated;
                componentAllocated += allocated;
                LoadState state = allocated == load.requestedPower() ? LoadState.POWERED
                        : localCapacity < load.requestedPower() && localCapacity <= remainingSupply + allocated
                        ? LoadState.SECTION_LIMIT : LoadState.INSUFFICIENT_POWER;
                loadResults.put(load.trainId(), new LoadResult(state, allocated, load.requestedPower()));
            }

            totalAvailable = saturatedAdd(totalAvailable, capacity);
            totalAllocated = saturatedAdd(totalAllocated, componentAllocated);
            for (String id : component) {
                Section section = byId.get(id);
                SectionState state = !section.enabled() ? SectionState.ISOLATED
                        : hasMatchingSource ? SectionState.POWERED
                        : hasWrongVoltage ? SectionState.VOLTAGE_MISMATCH : SectionState.NO_SUPPLY;
                long allocated = componentLoads.stream()
                        .filter(load -> load.sectionId().equals(id))
                        .map(load -> loadResults.get(load.trainId()))
                        .filter(Objects::nonNull).mapToLong(LoadResult::allocatedPower).sum();
                sectionResults.put(id, new SectionResult(state, component.get(0),
                        hasMatchingSource ? capacity : 0, allocated,
                        Math.max(0, section.maxPower() - allocated), remainingSupply));
            }
        }
        return new Snapshot(sectionResults, loadResults, totalAvailable, totalAllocated);
    }

    private static List<String> collectComponent(String root, Map<String, Set<String>> adjacency, Set<String> visited) {
        List<String> result = new ArrayList<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            String current = queue.removeFirst();
            result.add(current);
            adjacency.get(current).stream().sorted().forEach(next -> {
                if (visited.add(next)) queue.addLast(next);
            });
        }
        result.sort(String::compareTo);
        return result;
    }

    private static long saturatedAdd(long first, long second) {
        if (second > Long.MAX_VALUE - first) return Long.MAX_VALUE;
        return first + second;
    }

    private static void requireKnown(Map<String, Section> sections, String id) {
        if (!sections.containsKey(id)) throw new IllegalArgumentException("Unknown electrical section: " + id);
    }

    private static String requireId(String value, String field) {
        Objects.requireNonNull(value, field);
        if (value.isBlank()) throw new IllegalArgumentException(field + " cannot be blank");
        return value;
    }
}
