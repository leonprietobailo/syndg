package com.leonprieto.unir.tfe.healing.orchestrator.api;

import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import java.util.List;

public record RepairResult(
        boolean accepted,
        String status,
        ValidationReport beforeReport,
        ValidationReport afterReport,
        List<OperationResult> operations,
        List<String> errors) {
}
