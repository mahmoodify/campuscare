package com.campuscare.monitoring;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Runs the periodic checks (health, database, time-window rules) every few seconds. */
@Component
@ConditionalOnProperty(prefix = "campuscare.monitoring", name = "enabled", havingValue = "true", matchIfMissing = true)
public class MonitoringScheduler {

    private final Monitor monitor;

    public MonitoringScheduler(Monitor monitor) {
        this.monitor = monitor;
    }

    @Scheduled(initialDelayString = "${campuscare.monitoring.initial-delay-ms:20000}",
            fixedDelayString = "${campuscare.monitoring.check-interval-ms:10000}")
    public void tick() {
        monitor.tick();
    }
}
