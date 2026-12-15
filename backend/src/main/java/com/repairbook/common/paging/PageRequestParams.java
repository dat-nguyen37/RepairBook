package com.repairbook.common.paging;

import com.repairbook.common.error.BusinessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

public record PageRequestParams(
        Integer page,
        Integer size,
        String sort,
        Boolean withTotal
) {
    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    public int resolvedPage() {
        int value = page == null ? DEFAULT_PAGE : page;
        if (value < 0) {
            throw new BusinessException(
                    "INVALID_PAGE_NUMBER",
                    "Số trang phải lớn hơn hoặc bằng 0.",
                    HttpStatus.BAD_REQUEST
            );
        }
        return value;
    }

    public int resolvedSize() {
        int value = size == null ? DEFAULT_SIZE : size;
        if (value < 1 || value > MAX_SIZE) {
            throw new BusinessException(
                    "INVALID_PAGE_SIZE",
                    "Kích thước trang phải nằm trong khoảng từ 1 đến " + MAX_SIZE + ".",
                    HttpStatus.BAD_REQUEST
            );
        }
        return value;
    }

    public boolean resolvedWithTotal() {
        return withTotal == null || withTotal;
    }

    public Pageable toPageable(SortWhitelist sortWhitelist) {
        return PageRequest.of(resolvedPage(), resolvedSize(), sortWhitelist.resolve(sort));
    }
}
