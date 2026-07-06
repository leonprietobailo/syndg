package com.leonprieto.unir.tfe.validation.core;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public record ValidationReport(Instant generatedAt, List<ValidationViolation> violations) {

    public ValidationReport {
        generatedAt = generatedAt == null ? Instant.now() : generatedAt;
        violations = violations == null ? List.of() : List.copyOf(violations);
    }

    public static ValidationReport empty() {
        return new ValidationReport(Instant.now(), List.of());
    }

    public static ValidationReport from(List<ValidationViolation> violations) {
        return new ValidationReport(Instant.now(), violations);
    }

    public boolean valid() {
        return violations.stream().noneMatch(violation -> violation.severity().isBlocking());
    }

    public int totalViolations() {
        return violations.size();
    }

    public long blockingViolations() {
        return violations.stream().filter(violation -> violation.severity().isBlocking()).count();
    }

    public long criticalViolations() {
        return violations.stream().filter(violation -> violation.severity() == Severity.CRITICAL).count();
    }

    public Map<Severity, Long> totalsBySeverity() {
        return violations.stream()
                .collect(Collectors.groupingBy(ValidationViolation::severity, Collectors.counting()));
    }

    public String fingerprint() {
        if (violations.isEmpty()) {
            return "";
        }

        String canonicalViolations = violations.stream()
                .map(violation -> String.join(":",
                        violation.ruleId(),
                        violation.entityType(),
                        violation.entityId(),
                        violation.fieldPath(),
                        Objects.toString(violation.currentValue(), "")))
                .sorted()
                .collect(Collectors.joining("|"));

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(canonicalViolations.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 digest is not available", e);
        }
    }

    public List<ValidationViolation> sortedViolations() {
        return violations.stream()
                .sorted(Comparator
                        .comparing(ValidationViolation::entityType)
                        .thenComparing(ValidationViolation::entityId)
                        .thenComparing(ValidationViolation::ruleId)
                        .thenComparing(ValidationViolation::fieldPath))
                .toList();
    }
}
