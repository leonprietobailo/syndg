package com.leonprieto.unir.tfe.healing.orchestrator.api;

import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import java.util.List;

public record HealingRunResult(
        String sessionId,
        String status,
        int iterations,
        ValidationSummary finalSummary,
        List<String> stopReasons) {
}
