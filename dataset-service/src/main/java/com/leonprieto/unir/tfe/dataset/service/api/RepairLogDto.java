package com.leonprieto.unir.tfe.dataset.service.api;

import java.util.List;

public record RepairLogDto(
        RepairSessionDto session,
        List<IterationLogDto> iterations,
        List<OperationLogDto> operations) {

    public record IterationLogDto(
            Long id,
            Integer iterationNumber,
            String status,
            String promptSummary,
            String beforeReport,
            String afterReport) {
    }

    public record OperationLogDto(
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
