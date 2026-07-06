package com.leonprieto.unir.tfe.dataset.service.api;

import java.util.Map;

public record OperationResult(
        RepairOperation operation,
        String status,
        Map<String, Object> beforeSnapshot,
        Map<String, Object> afterSnapshot,
        String errorMessage) {

    public static OperationResult applied(
            RepairOperation operation,
            Map<String, Object> beforeSnapshot,
            Map<String, Object> afterSnapshot) {
        return new OperationResult(operation, "APPLIED", beforeSnapshot, afterSnapshot, null);
    }

    public static OperationResult rejected(RepairOperation operation, String errorMessage) {
        return new OperationResult(operation, "REJECTED", Map.of(), Map.of(), errorMessage);
    }
}
