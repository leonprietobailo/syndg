package com.leonprieto.unir.tfe.healing.orchestrator.api;

public record DatasetInitializationCounts(
        int customerCount,
        int productCount,
        int orderCount,
        int orderLineCount) {
}
