package com.repairbook.common.paging;

import com.repairbook.common.error.BusinessException;
import org.springframework.http.HttpStatus;

public record CursorRequest(
        Integer limit,
        String cursor
) {
    public static final int DEFAULT_LIMIT = 50;
    public static final int MAX_LIMIT = 100;

    public int resolvedLimit() {
        int value = limit == null ? DEFAULT_LIMIT : limit;
        if (value < 1 || value > MAX_LIMIT) {
            throw new BusinessException(
                    "INVALID_CURSOR_LIMIT",
                    "Số bản ghi mỗi lần tải phải nằm trong khoảng từ 1 đến " + MAX_LIMIT + ".",
                    HttpStatus.BAD_REQUEST
            );
        }
        return value;
    }
}
