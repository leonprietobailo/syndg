package com.leonprieto.unir.tfe.dataset.service.api;

import java.util.List;

public record RepairOperationBatch(String sessionId, Integer iterationNumber, List<RepairOperation> operations) {

    public RepairOperationBatch {
        operations = operations == null ? List.of() : List.copyOf(operations);
    }
}
