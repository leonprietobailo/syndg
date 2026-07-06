package com.leonprieto.unir.tfe.dataset.demo.catalog;

public record DemoDatabaseOption(
        String id,
        String name,
        String description,
        boolean defaultDatabase) {
}
