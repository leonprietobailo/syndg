package com.leonprieto.unir.tfe.dataset.demo.catalog;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class DemoDatabaseCatalog {

    private final List<DemoDatabase> databases;
    private final Map<String, DemoDatabase> byId;
    private final DemoDatabase defaultDatabase;

    public DemoDatabaseCatalog(List<DemoDatabase> databases) {
        if (databases == null || databases.isEmpty()) {
            throw new IllegalArgumentException("At least one demo database must be configured");
        }
        this.databases = List.copyOf(databases);
        this.byId = this.databases.stream()
                .collect(Collectors.toUnmodifiableMap(DemoDatabase::id, Function.identity()));
        List<DemoDatabase> defaults = this.databases.stream()
                .filter(DemoDatabase::defaultDatabase)
                .toList();
        if (defaults.size() != 1) {
            throw new IllegalArgumentException("Exactly one demo database must be marked as default");
        }
        this.defaultDatabase = defaults.getFirst();
    }

    public List<DemoDatabase> databases() {
        return databases;
    }

    public List<DemoDatabaseOption> options() {
        return databases.stream()
                .map(DemoDatabase::toOption)
                .toList();
    }

    public DemoDatabase defaultDatabase() {
        return defaultDatabase;
    }

    public DemoDatabase resolve(String databaseId) {
        if (databaseId == null || databaseId.isBlank()) {
            return defaultDatabase;
        }
        DemoDatabase found = byId.get(databaseId.trim());
        if (found == null) {
            throw new DemoDatabaseNotFoundException(databaseId);
        }
        return found;
    }
}
