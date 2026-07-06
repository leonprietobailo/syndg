package com.leonprieto.unir.tfe.healing.orchestrator.api;

import java.time.Instant;

public record RepairSessionDto(
        String id,
        String status,
        Instant createdAt,
        Instant completedAt,
        Integer initialViolationCount,
        Integer finalViolationCount,
        String notes) {
}
