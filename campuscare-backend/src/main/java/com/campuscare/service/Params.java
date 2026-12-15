package com.campuscare.service;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/** Parsing of query parameters, with friendly 400 errors. */
final class Params {
    private Params() {}

    static Integer integer(String field, String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Integer.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw ApiException.validation(field, "The value of " + field + " must be a whole number.");
        }
    }

    /** Case-insensitive. Returns null when the value is missing or blank. */
    static <E extends Enum<E>> E enumValue(Class<E> type, String field, String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            String allowed = Arrays.stream(type.getEnumConstants()).map(Enum::name).collect(Collectors.joining(", "));
            throw ApiException.validation(field, "The value of " + field + " must be one of: " + allowed + ".");
        }
    }
}
