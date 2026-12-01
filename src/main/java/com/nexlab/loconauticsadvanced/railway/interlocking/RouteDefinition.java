package com.nexlab.loconauticsadvanced.railway.interlocking;
import java.util.Objects;
import java.util.Set;
/** Immutable description of a route through the railway network. */
public record RouteDefinition(String id, Set<String> sections, Set<String> conflicts) {
    public RouteDefinition {
        id = requireId(id, "id");
        sections = Set.copyOf(Objects.requireNonNull(sections, "sections"));
        conflicts = Set.copyOf(Objects.requireNonNull(conflicts, "conflicts"));
        if (sections.isEmpty()) throw new IllegalArgumentException("A route must contain at least one section");
        if (conflicts.contains(id)) throw new IllegalArgumentException("A route cannot conflict with itself");
    }
    private static String requireId(String value, String field) {
        Objects.requireNonNull(value, field);
        if (value.isBlank()) throw new IllegalArgumentException(field + " cannot be blank");
        return value;
    }
}
