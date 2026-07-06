package com.leonprieto.unir.tfe.dataset.service.api;

import com.leonprieto.unir.tfe.validation.core.ValidationTarget;
import java.util.List;
import java.util.Map;

public record ListValidationIssueContext(
        ValidationTarget target,
        int offset,
        int limit,
        int totalRecords,
        boolean hasMore,
        List<Map<String, Object>> records) {

    public ListValidationIssueContext {
        offset = Math.max(offset, 0);
        limit = Math.max(limit, 0);
        totalRecords = Math.max(totalRecords, 0);
        records = records == null ? List.of() : List.copyOf(records);
    }
}
