package com.campuscare.domain;

/** Declared from lowest to highest, so rank() is 1 (LOW) to 3 (HIGH). */
public enum Priority {
    LOW, MEDIUM, HIGH;

    public int rank() {
        return ordinal() + 1;
    }
}
