package com.leonprieto.unir.tfe.validation.core;

import java.util.List;
import java.util.Objects;

public record ValidationWorkItem(
        String workItemId,
        ValidationTarget target,
        Severity severity,
        String fieldPath,
        String currentValue,
        String message,
        String repairHint,
        int affectedCount,
        List<String> sampleEntityIds,
        List<String> sampleViolationIds,
        boolean truncated) {

    public ValidationWorkItem {
        workItemId = requireText(workItemId, "workItemId");
        target = Objects.requireNonNull(target, "target must not be null");
        severity = severity == null ? Severity.ERROR : severity;
        fieldPath = normalize(fieldPath);
        currentValue = normalize(currentValue);
        message = requireText(message, "message");
        repairHint = normalize(repairHint);
        affectedCount = Math.max(affectedCount, 1);
        sampleEntityIds = sampleEntityIds == null ? List.of() : List.copyOf(sampleEntityIds);
        sampleViolationIds = sampleViolationIds == null ? List.of() : List.copyOf(sampleViolationIds);
    }

    private static String requireText(String value, String fieldName) {
        String normalized = normalize(value);
        if (normalized.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return normalized;
    }

    private static String normalize(String value) {
        return Objects.toString(value, "");
    }
}
