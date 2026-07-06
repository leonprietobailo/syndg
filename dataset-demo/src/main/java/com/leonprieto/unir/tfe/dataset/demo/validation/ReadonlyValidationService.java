package com.leonprieto.unir.tfe.dataset.demo.validation;

import com.leonprieto.unir.tfe.dataset.model.validation.DatasetValidationRules;
import com.leonprieto.unir.tfe.dataset.model.validation.DatasetValidator;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import com.leonprieto.unir.tfe.validation.core.ValidationViolation;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReadonlyValidationService {

    private final DatasetValidator datasetValidator;

    public ReadonlyValidationService(DatasetValidator datasetValidator) {
        this.datasetValidator = datasetValidator;
    }

    @Transactional(readOnly = true)
    public ValidationReport report() {
        return datasetValidator.validateAll();
    }

    @Transactional(readOnly = true)
    public ValidationSummary summary() {
        return summary(datasetValidator.validateAll());
    }

    private ValidationSummary summary(ValidationReport report) {
        ValidationReport effectiveReport = report == null ? ValidationReport.empty() : report;
        Map<String, Long> totalsByEntityType = effectiveReport.violations().stream()
                .collect(Collectors.groupingBy(
                        ValidationViolation::entityType,
                        LinkedHashMap::new,
                        Collectors.counting()));
        Map<ValidationKind, Long> totalsByValidationKind = new EnumMap<>(ValidationKind.class);
        effectiveReport.violations()
                .forEach(violation -> totalsByValidationKind.merge(kindFor(violation), 1L, Long::sum));
        return new ValidationSummary(
                effectiveReport.generatedAt(),
                effectiveReport.valid(),
                effectiveReport.totalViolations(),
                effectiveReport.blockingViolations(),
                effectiveReport.fingerprint(),
                effectiveReport.totalsBySeverity(),
                totalsByEntityType,
                totalsByValidationKind);
    }

    private ValidationKind kindFor(ValidationViolation violation) {
        return DatasetValidationRules.catalog().stream()
                .anyMatch(definition -> definition.entityType().equals(violation.entityType())
                        && definition.ruleId().equals(violation.ruleId())
                        && definition.validationKind() == ValidationKind.LIST)
                ? ValidationKind.LIST
                : ValidationKind.ENTITY;
    }
}
