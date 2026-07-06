package com.leonprieto.unir.tfe.healing.orchestrator.api;

import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;

public record IterationAuditRequest(
        String sessionId,
        Integer iterationNumber,
        String status,
        String entityType,
        ValidationKind validationKind,
        String workItemId,
        String promptSummary,
        ValidationSummary beforeSummary,
        ValidationSummary afterSummary) {
}
