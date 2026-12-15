package com.campuscare.monitoring;

/**
 * Used when Telegram is not switched on. {@link AlertCenter} already writes every alert to the log,
 * so there is nothing more to do here.
 */
public final class LogAlertSender implements AlertSender {

    @Override
    public boolean send(String text) {
        return true;
    }

    @Override
    public String channel() {
        return "log";
    }
}
