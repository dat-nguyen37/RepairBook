package com.repairbook.expense.application;

import java.time.Instant;
import java.util.List;

public record ExpenseDetailView(
        ExpenseSummaryView summary,
        List<AttachmentItem> attachments
) {
    public record AttachmentItem(
            Long id,
            String originalName,
            String contentType,
            long sizeBytes,
            boolean hasThumbnail,
            Instant createdAt
    ) {
    }
}
