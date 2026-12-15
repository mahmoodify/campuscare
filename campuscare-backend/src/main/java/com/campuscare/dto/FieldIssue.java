package com.campuscare.dto;

/** One problem with one input field, listed in the "details" of a 400 response. */
public record FieldIssue(String field, String message) {}
