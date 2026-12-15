package com.campuscare.rules;

import java.util.ArrayList;
import java.util.List;

public final class Paging {
    public static final int DEFAULT_PER_PAGE = 10;
    public static final int MAX_PER_PAGE = 100;

    private Paging() {}

    public static int perPage(Integer requested) {
        if (requested == null) return DEFAULT_PER_PAGE;
        return Math.min(Math.max(requested, 1), MAX_PER_PAGE);
    }

    public static int page(Integer requested) {
        if (requested == null) return 1;
        return Math.max(requested, 1);
    }

    public static <T> PageSlice<T> slice(List<T> all, Integer page, Integer perPage) {
        int size = perPage(perPage);
        int number = page(page);
        long from = (long) (number - 1) * size;
        List<T> items = new ArrayList<>();
        if (from < all.size()) {
            int end = (int) Math.min(from + size, (long) all.size());
            items.addAll(all.subList((int) from, end));
        }
        return new PageSlice<>(items, all.size(), number, size);
    }
}
