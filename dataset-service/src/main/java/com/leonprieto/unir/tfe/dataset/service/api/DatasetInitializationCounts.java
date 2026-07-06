package com.leonprieto.unir.tfe.dataset.service.api;

public record DatasetInitializationCounts(
        int customerCount,
        int productCount,
        int orderCount,
        int orderLineCount) {

    public long total() {
        return (long) customerCount + productCount + orderCount + orderLineCount;
    }
}
