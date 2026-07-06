package com.leonprieto.unir.tfe.dataset.demo.catalog;

public class DemoDatabaseNotFoundException extends RuntimeException {

    public DemoDatabaseNotFoundException(String databaseId) {
        super("Demo database was not found: " + databaseId);
    }
}
