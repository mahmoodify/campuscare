package com.campuscare.monitoring;

/** Where the monitoring code counts events (Micrometer in the running app, nothing in plain unit tests). */
@FunctionalInterface
public interface Metrics {

    /** @param tags alternating tag names and values: "rule", "database", "outcome", "raised" */
    void count(String name, String... tags);

    Metrics NONE = (name, tags) -> {};
}
