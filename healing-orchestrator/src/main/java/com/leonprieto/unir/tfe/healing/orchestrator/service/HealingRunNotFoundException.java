package com.leonprieto.unir.tfe.healing.orchestrator.service;

public class HealingRunNotFoundException extends RuntimeException {

    public HealingRunNotFoundException(String message) {
        super(message);
    }
}
