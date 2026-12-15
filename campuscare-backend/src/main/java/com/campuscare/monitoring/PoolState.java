package com.campuscare.monitoring;

/** A snapshot of the database connection pool. */
public record PoolState(int active, int max, int idle, int waiting) {

    /** No connection is free and the pool cannot grow any more. */
    public boolean exhausted() {
        return max > 0 && active >= max;
    }
}
