package com.leonprieto.unir.tfe.healing.orchestrator.service;

public class HealingRunAlreadyRunningException extends RuntimeException {

    public HealingRunAlreadyRunningException(String message) {
        super(message);
    }
}
