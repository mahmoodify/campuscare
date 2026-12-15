package com.campuscare.monitoring;

/** Delivers one alert text to people. */
public interface AlertSender {

    /** @return true when the text was delivered (or, for the log-only sender, written to the log). Never throws. */
    boolean send(String text);

    /** "telegram" or "log". */
    String channel();
}
