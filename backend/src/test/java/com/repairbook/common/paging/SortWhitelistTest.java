package com.repairbook.common.paging;

import com.repairbook.common.error.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SortWhitelistTest {

    private final SortWhitelist whitelist = SortWhitelist.ofMap(
            Map.of("createdAt", "createdAt", "name", "fullName"),
            Sort.by(Sort.Direction.DESC, "createdAt")
    );

    @Test
    void returnsDefaultSortWhenParamIsBlank() {
        assertThat(whitelist.resolve(null)).isEqualTo(Sort.by(Sort.Direction.DESC, "createdAt"));
        assertThat(whitelist.resolve("   ")).isEqualTo(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    @Test
    void resolvesAllowedFieldsAndDirections() {
        Sort sort = whitelist.resolve("name,asc;createdAt,desc");

        assertThat(sort.getOrderFor("fullName")).isNotNull();
        assertThat(sort.getOrderFor("fullName").getDirection()).isEqualTo(Sort.Direction.ASC);
        assertThat(sort.getOrderFor("createdAt")).isNotNull();
        assertThat(sort.getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void rejectsFieldOutsideWhitelist() {
        assertThatThrownBy(() -> whitelist.resolve("passwordHash,asc"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getCode()).isEqualTo("INVALID_SORT_FIELD");
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                });
    }

    @Test
    void rejectsInvalidSortDirection() {
        assertThatThrownBy(() -> whitelist.resolve("createdAt,random"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("INVALID_SORT_DIRECTION"));
    }

    @Test
    void enforcesPageSizeMaximumOf100() {
        PageRequestParams valid = new PageRequestParams(0, 100, "createdAt,desc", true);
        Pageable pageable = valid.toPageable(whitelist);
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(100);

        PageRequestParams tooLarge = new PageRequestParams(0, 101, null, true);
        assertThatThrownBy(() -> tooLarge.toPageable(whitelist))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("INVALID_PAGE_SIZE"));

        CursorRequest cursorTooLarge = new CursorRequest(101, null);
        assertThatThrownBy(cursorTooLarge::resolvedLimit)
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("INVALID_CURSOR_LIMIT"));
    }
}
