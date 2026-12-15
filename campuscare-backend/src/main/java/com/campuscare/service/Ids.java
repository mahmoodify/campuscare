package com.campuscare.service;

/** Ids are numbers in the database and strings in the API. */
final class Ids {
    private Ids() {}

    /** Returns null when the text is not a positive whole number. */
    static Long parse(String raw) {
        if (raw == null) return null;
        String text = raw.trim();
        if (text.isEmpty() || text.length() > 18) return null;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') return null;
        }
        long value = Long.parseLong(text);
        return value > 0 ? value : null;
    }
}
