package com.campuscare.service;

import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Component;

/** Demo switch that pretends the AI service is down, to show FR-11 without a real outage. */
@Component
public class AiSimulation {

    private final AtomicBoolean down = new AtomicBoolean(false);

    public boolean isDown() {
        return down.get();
    }

    public void setDown(boolean value) {
        down.set(value);
    }
}
