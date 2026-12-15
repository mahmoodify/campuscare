package com.campuscare.rules;

import java.util.List;

public record PageSlice<T>(List<T> items, int total, int page, int perPage) {}
