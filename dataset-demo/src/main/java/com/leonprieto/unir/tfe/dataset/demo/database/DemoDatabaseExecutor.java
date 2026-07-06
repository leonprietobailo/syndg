package com.leonprieto.unir.tfe.dataset.demo.database;

import com.leonprieto.unir.tfe.dataset.demo.catalog.DemoDatabaseCatalog;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

@Component
public class DemoDatabaseExecutor {

    private final DemoDatabaseCatalog catalog;

    public DemoDatabaseExecutor(DemoDatabaseCatalog catalog) {
        this.catalog = catalog;
    }

    public <T> T call(String databaseId, Supplier<T> supplier) {
        String resolvedId = catalog.resolve(databaseId).id();
        DemoDatabaseContext.set(resolvedId);
        try {
            return supplier.get();
        } finally {
            DemoDatabaseContext.clear();
        }
    }
}
