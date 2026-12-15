package com.campuscare.rules;

import com.campuscare.domain.Priority;
import java.time.Instant;
import java.util.Comparator;
import java.util.Set;
import java.util.function.Function;

/** Sort options of GET /reports: createdAt, -createdAt, priority, -priority. Ties are broken newest first. */
public final class ReportOrdering {
    public static final String DEFAULT = "-createdAt";
    private static final Set<String> VALID = Set.of("createdAt", "-createdAt", "priority", "-priority");

    private ReportOrdering() {}

    public static boolean isValid(String sort) {
        return sort == null || VALID.contains(sort);
    }

    public static <T> Comparator<T> comparator(String sort, Function<T, Priority> priority, Function<T, Instant> createdAt) {
        String value = sort == null ? DEFAULT : sort;
        int direction = value.startsWith("-") ? -1 : 1;
        boolean byPriority = value.endsWith("priority");
        Comparator<T> newestFirst = (a, b) -> createdAt.apply(b).compareTo(createdAt.apply(a));
        Comparator<T> primary = byPriority
                ? (a, b) -> Integer.compare(priority.apply(a).rank(), priority.apply(b).rank()) * direction
                : (a, b) -> createdAt.apply(a).compareTo(createdAt.apply(b)) * direction;
        return primary.thenComparing(newestFirst);
    }
}
