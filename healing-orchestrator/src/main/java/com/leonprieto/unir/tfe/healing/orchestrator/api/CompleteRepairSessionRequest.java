package com.leonprieto.unir.tfe.healing.orchestrator.api;

public record CompleteRepairSessionRequest(String status, Integer finalViolationCount) {
}
