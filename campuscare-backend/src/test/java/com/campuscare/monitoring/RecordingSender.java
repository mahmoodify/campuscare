package com.campuscare.monitoring;

import java.util.ArrayList;
import java.util.List;

/** Keeps the alert texts in a list instead of sending them. */
public class RecordingSender implements AlertSender {
    public final List<String> sent = new ArrayList<>();
    public boolean result = true;
    public RuntimeException failure;

    @Override
    public boolean send(String text) {
        if (failure != null) throw failure;
        sent.add(text);
        return result;
    }

    @Override
    public String channel() {
        return "test";
    }
}
