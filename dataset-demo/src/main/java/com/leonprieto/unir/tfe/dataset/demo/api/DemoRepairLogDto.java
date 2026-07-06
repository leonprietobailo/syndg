package com.leonprieto.unir.tfe.dataset.demo.api;

import java.time.Instant;
import java.util.List;

public record DemoRepairLogDto(
        DemoRepairSessionDto session,
        List<DemoIterationLogDto> iterations,
        List<DemoOperationLogDto> operations) {

    public static DemoRepairLogDto empty() {
        return new DemoRepairLogDto(null, List.of(), List.of());
    }

    public record DemoRepairSessionDto(
            String id,
            String status,
            Instant createdAt,
            Instant completedAt,
            Integer initialViolationCount,
            Integer finalViolationCount,
            String notes) {
    }

    public record DemoIterationLogDto(
            Long id,
            Integer iterationNumber,
            String status,
            String promptSummary,
            String beforeReport,
            String afterReport) {
    }

    public record DemoOperationLogDto(
            Long id,
            Integer iterationNumber,
            String operationType,
            String entityType,
            String entityId,
            String status,
            String reason,
            String beforeSnapshot,
            String afterSnapshot,
            String errorMessage) {
    }
}
