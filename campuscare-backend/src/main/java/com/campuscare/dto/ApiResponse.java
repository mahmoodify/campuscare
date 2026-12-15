package com.campuscare.dto;

import com.campuscare.rules.PageSlice;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** Success envelope: { success, message, data, meta }. "meta" only appears on lists. */
public record ApiResponse<T>(boolean success, String message, T data, @JsonInclude(JsonInclude.Include.NON_NULL) Meta meta) {

    public record Meta(int total, int page, int perPage) {}

    public static <T> ApiResponse<T> ok(String message, T data) {
        return new ApiResponse<>(true, message, data, null);
    }

    public static <T> ApiResponse<List<T>> page(String message, PageSlice<T> slice) {
        return new ApiResponse<>(true, message, slice.items(), new Meta(slice.total(), slice.page(), slice.perPage()));
    }
}
