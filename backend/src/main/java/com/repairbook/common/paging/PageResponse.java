package com.repairbook.common.paging;

import org.springframework.data.domain.Page;

import java.util.List;

public record PageResponse<T>(
        List<T> items,
        int page,
        int size,
        Long totalItems,
        Integer totalPages
) {
    public static <T> PageResponse<T> from(Page<T> springPage) {
        return new PageResponse<>(
                springPage.getContent(),
                springPage.getNumber(),
                springPage.getSize(),
                springPage.getTotalElements(),
                springPage.getTotalPages()
        );
    }

    public static <T> PageResponse<T> withoutTotal(List<T> items, int page, int size) {
        return new PageResponse<>(List.copyOf(items), page, size, null, null);
    }
}
