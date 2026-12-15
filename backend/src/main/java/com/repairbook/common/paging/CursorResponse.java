package com.repairbook.common.paging;

import java.util.List;

public record CursorResponse<T>(
        List<T> items,
        String nextCursor,
        boolean hasMore
) {
    public static <T> CursorResponse<T> of(List<T> items, String nextCursor, boolean hasMore) {
        return new CursorResponse<>(List.copyOf(items), nextCursor, hasMore);
    }
}
