package com.leonprieto.unir.tfe.dataset.demo.database;

public final class DemoDatabaseContext {

    private static final ThreadLocal<String> CURRENT_DATABASE = new ThreadLocal<>();

    private DemoDatabaseContext() {
    }

    public static void set(String databaseId) {
        CURRENT_DATABASE.set(databaseId);
    }

    public static String get() {
        return CURRENT_DATABASE.get();
    }

    public static void clear() {
        CURRENT_DATABASE.remove();
    }
}
