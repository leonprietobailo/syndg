package com.leonprieto.unir.tfe.dataset.service.repair;

import com.leonprieto.unir.tfe.dataset.service.api.RepairResult;

public class RepairRejectedException extends RuntimeException {

    private final RepairResult result;

    public RepairRejectedException(RepairResult result) {
        super(result.errors().isEmpty() ? result.status() : String.join("; ", result.errors()));
        this.result = result;
    }

    public RepairResult result() {
        return result;
    }
}
