package com.leonprieto.unir.tfe.dataset.service.api;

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
