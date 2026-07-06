package com.leonprieto.unir.tfe.dataset.service.api;

import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import java.util.List;

public record RepairResult(
        boolean accepted,
        String status,
        ValidationReport beforeReport,
        ValidationReport afterReport,
        List<OperationResult> operations,
        List<String> errors) {

    public RepairResult {
        operations = operations == null ? List.of() : List.copyOf(operations);
        errors = errors == null ? List.of() : List.copyOf(errors);
    }
}
