package com.leonprieto.unir.tfe.healing.orchestrator.api;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record RepairOperation(
        String operationType,
        String entityType,
        Long entityId,
        Long expectedVersion,
        Map<String, Object> changes,
        String reason,
        List<String> sourceViolationIds) {

    public RepairOperation {
        changes = changes == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(changes));
        sourceViolationIds = sourceViolationIds == null ? List.of() : List.copyOf(sourceViolationIds);
    }
}
