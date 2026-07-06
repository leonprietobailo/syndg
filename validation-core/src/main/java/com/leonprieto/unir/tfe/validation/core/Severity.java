package com.leonprieto.unir.tfe.validation.core;

public enum Severity {
    INFO(false),
    WARNING(false),
    ERROR(true),
    CRITICAL(true);

    private final boolean blocking;

    Severity(boolean blocking) {
        this.blocking = blocking;
    }

    public boolean isBlocking() {
        return blocking;
    }
}
