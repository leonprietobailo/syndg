package com.leonprieto.unir.tfe.validation.core;

import java.util.List;

public record ValidationRepairPlan(List<ValidationRepairPhase> phases) {

    public ValidationRepairPlan {
        phases = phases == null ? List.of() : List.copyOf(phases);
    }
}
