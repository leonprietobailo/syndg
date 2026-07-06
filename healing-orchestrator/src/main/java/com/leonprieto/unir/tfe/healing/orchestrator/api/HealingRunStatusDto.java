package com.leonprieto.unir.tfe.healing.orchestrator.api;

import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import java.time.Instant;
import java.util.List;

public record HealingRunStatusDto(
        String runId,
        String status,
        String sessionId,
        Instant startedAt,
        Instant completedAt,
        long elapsedMillis,
        int iterations,
        String currentEntityType,
        ValidationKind currentValidationKind,
        String currentWorkItemId,
        ValidationSummary finalSummary,
        List<String> stopReasons,
        String lastError) {

    public HealingRunStatusDto {
        stopReasons = stopReasons == null ? List.of() : List.copyOf(stopReasons);
    }
}
