package com.repairbook.expense.api.dto;

import java.time.Instant;
import java.util.List;

public record ExpenseDetailResponse(
        ExpenseSummaryResponse claim,
        List<AttachmentResponse> attachments
) {
    public record AttachmentResponse(
            Long id,
            String originalName,
            String contentType,
            long sizeBytes,
            boolean hasThumbnail,
            Instant createdAt
    ) {
    }
}
