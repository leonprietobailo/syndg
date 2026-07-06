package com.leonprieto.unir.tfe.healing.orchestrator.api;

import java.util.Map;

public record OperationResult(
        RepairOperation operation,
        String status,
        Map<String, Object> beforeSnapshot,
        Map<String, Object> afterSnapshot,
        String errorMessage) {
}
