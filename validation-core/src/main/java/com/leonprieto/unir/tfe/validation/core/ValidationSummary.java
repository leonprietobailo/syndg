package com.leonprieto.unir.tfe.validation.core;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record ValidationSummary(
        Instant generatedAt,
        boolean valid,
        int totalViolations,
        long blockingViolations,
        String fingerprint,
        Map<Severity, Long> totalsBySeverity,
        Map<String, Long> totalsByEntityType,
        Map<ValidationKind, Long> totalsByValidationKind) {

    public ValidationSummary {
        generatedAt = generatedAt == null ? Instant.now() : generatedAt;
        fingerprint = fingerprint == null ? "" : fingerprint;
        totalsBySeverity = immutable(totalsBySeverity);
        totalsByEntityType = immutable(totalsByEntityType);
        totalsByValidationKind = immutable(totalsByValidationKind);
    }

    private static <K, V> Map<K, V> immutable(Map<K, V> value) {
        return value == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(value));
    }
}
