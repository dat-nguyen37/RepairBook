package com.repairbook.common.paging;

import com.repairbook.common.error.BusinessException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Danh sách cột sắp xếp được phép (whitelist) nhằm tránh sắp xếp theo cột chưa có index
 * hoặc truyền tên cột không hợp lệ từ client.
 */
public final class SortWhitelist {

    private final Map<String, String> allowedFields;
    private final Sort defaultSort;

    private SortWhitelist(Map<String, String> allowedFields, Sort defaultSort) {
        if (allowedFields.isEmpty()) {
            throw new IllegalArgumentException("Danh sách cột sắp xếp không được rỗng");
        }
        this.allowedFields = Map.copyOf(allowedFields);
        this.defaultSort = Objects.requireNonNull(defaultSort, "Sắp xếp mặc định không được null");
    }

    public static SortWhitelist of(Sort defaultSort, String... fields) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String field : fields) {
            map.put(field, field);
        }
        return new SortWhitelist(map, defaultSort);
    }

    public static SortWhitelist ofMap(Map<String, String> fieldMapping, Sort defaultSort) {
        return new SortWhitelist(fieldMapping, defaultSort);
    }

    public Sort resolve(String sortParam) {
        if (sortParam == null || sortParam.isBlank()) {
            return defaultSort;
        }

        String[] clauses = sortParam.split(";");
        List<Sort.Order> orders = new ArrayList<>();

        for (String rawClause : clauses) {
            String clause = rawClause.trim();
            if (clause.isEmpty()) {
                continue;
            }
            String[] parts = clause.split(",");
            if (parts.length > 2) {
                throw new BusinessException(
                        "INVALID_SORT_PARAM",
                        "Định dạng tham số sắp xếp không hợp lệ: '" + clause + "'.",
                        HttpStatus.BAD_REQUEST
                );
            }

            String field = parts[0].trim();
            String mappedColumn = allowedFields.get(field);
            if (mappedColumn == null) {
                throw new BusinessException(
                        "INVALID_SORT_FIELD",
                        "Trường sắp xếp '" + field + "' không được hỗ trợ.",
                        HttpStatus.BAD_REQUEST
                );
            }

            Sort.Direction direction = Sort.Direction.ASC;
            if (parts.length == 2 && !parts[1].isBlank()) {
                String dirText = parts[1].trim().toLowerCase(Locale.ROOT);
                direction = switch (dirText) {
                    case "asc" -> Sort.Direction.ASC;
                    case "desc" -> Sort.Direction.DESC;
                    default -> throw new BusinessException(
                            "INVALID_SORT_DIRECTION",
                            "Hướng sắp xếp '" + parts[1].trim() + "' không hợp lệ (chỉ hỗ trợ asc hoặc desc).",
                            HttpStatus.BAD_REQUEST
                    );
                };
            }
            orders.add(new Sort.Order(direction, mappedColumn));
        }

        return orders.isEmpty() ? defaultSort : Sort.by(orders);
    }
}
