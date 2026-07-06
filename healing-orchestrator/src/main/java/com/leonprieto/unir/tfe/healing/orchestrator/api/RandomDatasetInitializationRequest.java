package com.leonprieto.unir.tfe.healing.orchestrator.api;

import java.time.LocalDate;

public record RandomDatasetInitializationRequest(
        Integer customerCount,
        Integer productCount,
        Integer orderCount,
        Integer orderLineCount,
        Long seed,
        LocalDate referenceDate) {
}
