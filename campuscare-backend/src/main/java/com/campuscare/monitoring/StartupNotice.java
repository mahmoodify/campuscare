package com.campuscare.monitoring;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Optional "backend started" message (ALERT_STARTUP_NOTICE=true), handy to confirm that Telegram is set up. */
@Component
public class StartupNotice {

    private final AlertCenter center;
    private final boolean enabled;

    public StartupNotice(AlertCenter center, @Value("${campuscare.alerts.startup-notice:false}") boolean enabled) {
        this.center = center;
        this.enabled = enabled;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void started() {
        if (enabled) center.notice("[INFO] CampusCare Backend started");
    }
}
