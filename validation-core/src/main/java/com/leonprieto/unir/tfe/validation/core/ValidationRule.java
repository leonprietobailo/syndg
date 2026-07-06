package com.leonprieto.unir.tfe.validation.core;

import java.util.List;

public interface ValidationRule<T> {

    String ruleId();

    String description();

    List<ValidationViolation> validate(T target, ValidationContext context);
}
