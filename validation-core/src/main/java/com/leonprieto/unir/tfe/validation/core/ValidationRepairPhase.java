package com.leonprieto.unir.tfe.validation.core;

import java.util.List;

public record ValidationRepairPhase(
        String entityType,
        List<String> parentEntityTypes,
        List<ValidationKind> validationKinds) {

    public ValidationRepairPhase {
        if (entityType == null || entityType.isBlank()) {
            throw new IllegalArgumentException("entityType must not be blank");
        }
        parentEntityTypes = parentEntityTypes == null ? List.of() : List.copyOf(parentEntityTypes);
        validationKinds = validationKinds == null || validationKinds.isEmpty()
                ? List.of(ValidationKind.ENTITY, ValidationKind.LIST)
                : List.copyOf(validationKinds);
    }
}
