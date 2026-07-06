package com.leonprieto.unir.tfe.healing.orchestrator.api;

import com.leonprieto.unir.tfe.validation.core.ValidationTarget;
import java.util.List;

public record ScopedRepairOperationBatch(
        String sessionId,
        Integer iterationNumber,
        ValidationTarget target,
        List<RepairOperation> operations) {

    public ScopedRepairOperationBatch {
        operations = operations == null ? List.of() : List.copyOf(operations);
    }
}
