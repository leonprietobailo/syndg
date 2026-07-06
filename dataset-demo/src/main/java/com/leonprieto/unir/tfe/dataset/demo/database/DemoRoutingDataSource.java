package com.leonprieto.unir.tfe.dataset.demo.database;

import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;

public class DemoRoutingDataSource extends AbstractRoutingDataSource {

    private final String defaultDatabaseId;

    public DemoRoutingDataSource(String defaultDatabaseId) {
        this.defaultDatabaseId = defaultDatabaseId;
        setLenientFallback(false);
    }

    @Override
    protected Object determineCurrentLookupKey() {
        String current = DemoDatabaseContext.get();
        return current == null || current.isBlank() ? defaultDatabaseId : current;
    }
}
