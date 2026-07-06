package com.leonprieto.unir.tfe.validation.core;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

public class ValidationRunner<T> {

    public ValidationReport run(Collection<? extends ValidationRule<T>> rules, T target, ValidationContext context) {
        Objects.requireNonNull(rules, "rules must not be null");
        Objects.requireNonNull(target, "target must not be null");
        ValidationContext effectiveContext = context == null ? ValidationContext.system() : context;
        List<ValidationViolation> violations = rules.stream()
                .flatMap(rule -> rule.validate(target, effectiveContext).stream())
                .toList();
        return ValidationReport.from(violations);
    }
}
