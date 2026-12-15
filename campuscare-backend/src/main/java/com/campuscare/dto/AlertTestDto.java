package com.campuscare.dto;

/** Result of the test alert: which channel was used and whether the message was delivered. */
public record AlertTestDto(String channel, boolean delivered) {}
