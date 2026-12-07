package com.autohive.common.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import org.springframework.data.domain.Page;

/** Standard success envelope: {@code {"success":true,"data":...,"meta":{...}}}. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(boolean success, T data, PageMeta meta) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null);
    }

    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(true, null, null);
    }

    public static <T> ApiResponse<List<T>> page(Page<T> page) {
        return new ApiResponse<>(true, page.getContent(), PageMeta.from(page));
    }

    public record PageMeta(int page, int size, long totalElements, int totalPages) {
        static PageMeta from(Page<?> p) {
            return new PageMeta(p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
        }
    }
}
