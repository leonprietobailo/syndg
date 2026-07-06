package com.leonprieto.unir.tfe.dataset.service.api;

import java.time.LocalDate;

public record RandomDatasetInitializationRequest(
        Integer customerCount,
        Integer productCount,
        Integer orderCount,
        Integer orderLineCount,
        Long seed,
        LocalDate referenceDate) {
}
