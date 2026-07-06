package com.leonprieto.unir.tfe.validation.core;

import java.util.Objects;

public record ValidationTarget(
        String entityType,
        ValidationKind validationKind,
        String ruleId,
        String entityId,
        String groupKey) {

    public ValidationTarget {
        entityType = requireText(entityType, "entityType");
        validationKind = validationKind == null ? ValidationKind.ENTITY : validationKind;
        ruleId = requireText(ruleId, "ruleId");
        entityId = normalize(entityId);
        groupKey = normalize(groupKey);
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
