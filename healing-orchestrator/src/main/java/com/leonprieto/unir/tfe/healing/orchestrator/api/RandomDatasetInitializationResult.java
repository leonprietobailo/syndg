package com.leonprieto.unir.tfe.healing.orchestrator.api;

import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import java.time.LocalDate;
import java.util.List;

public record RandomDatasetInitializationResult(
        DatasetInitializationCounts requestedCounts,
        DatasetInitializationCounts createdCounts,
        long seed,
        LocalDate referenceDate,
        List<String> warnings,
        ValidationSummary validationSummary) {

    public RandomDatasetInitializationResult {
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }
}
