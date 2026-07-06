package com.leonprieto.unir.tfe.validation.core;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

public record ValidationViolation(
        String violationId,
        String entityType,
        String entityId,
        String ruleId,
        Severity severity,
        String fieldPath,
        String currentValue,
        String message,
        String repairHint) {

    public ValidationViolation {
        entityType = requireText(entityType, "entityType");
        entityId = requireText(entityId, "entityId");
        ruleId = requireText(ruleId, "ruleId");
        severity = severity == null ? Severity.ERROR : severity;
        fieldPath = normalize(fieldPath);
        currentValue = normalize(currentValue);
        message = requireText(message, "message");
        repairHint = normalize(repairHint);
        violationId = normalize(violationId);
        if (violationId.isBlank()) {
            violationId = stableId(entityType, entityId, ruleId, fieldPath, currentValue, message);
        }
    }

    public static ValidationViolation of(
            String entityType,
            Object entityId,
            String ruleId,
            Severity severity,
            String fieldPath,
            Object currentValue,
            String message,
            String repairHint) {
        return new ValidationViolation(
                null,
                entityType,
                String.valueOf(entityId),
                ruleId,
                severity,
                fieldPath,
                currentValue == null ? null : String.valueOf(currentValue),
                message,
                repairHint);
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

    private static String stableId(String... parts) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String part : parts) {
                digest.update(normalize(part).getBytes(StandardCharsets.UTF_8));
                digest.update((byte) 0);
            }
            return HexFormat.of().formatHex(digest.digest()).substring(0, 16);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 digest is not available", ex);
        }
    }
}
