package com.campuscare.rules;

import java.time.Instant;

/** FR-05 and FR-06: whole minutes between the report being created and a later moment. */
public final class Elapsed {
    private Elapsed() {}

    /** Returns null when the later moment has not happened yet. Never negative. */
    public static Long minutes(Instant created, Instant later) {
        if (later == null) return null;
        long millis = later.toEpochMilli() - created.toEpochMilli();
        return Math.max(0L, Math.round(millis / 60000.0));
    }
}
