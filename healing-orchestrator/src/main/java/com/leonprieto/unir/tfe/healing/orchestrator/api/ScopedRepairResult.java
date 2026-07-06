package com.leonprieto.unir.tfe.healing.orchestrator.api;

import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import com.leonprieto.unir.tfe.validation.core.ValidationTarget;
import java.util.List;

public record ScopedRepairResult(
        boolean accepted,
        String status,
        ValidationTarget target,
        ValidationSummary beforeSummary,
        ValidationSummary afterSummary,
        List<OperationResult> operations,
        List<String> errors) {

    public ScopedRepairResult {
        operations = operations == null ? List.of() : List.copyOf(operations);
        errors = errors == null ? List.of() : List.copyOf(errors);
    }
}
