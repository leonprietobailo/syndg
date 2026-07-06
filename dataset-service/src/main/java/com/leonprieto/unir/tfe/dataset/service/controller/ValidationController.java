package com.leonprieto.unir.tfe.dataset.service.controller;

import com.leonprieto.unir.tfe.dataset.service.validation.ValidationFacade;
import com.leonprieto.unir.tfe.dataset.service.api.ListValidationIssueContext;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationRepairPlan;
import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import com.leonprieto.unir.tfe.validation.core.ValidationWorkItem;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/validation")
public class ValidationController {

    private final ValidationFacade validationFacade;

    public ValidationController(ValidationFacade validationFacade) {
        this.validationFacade = validationFacade;
    }

    @PostMapping("/run")
    public ValidationReport runAll() {
        return validationFacade.runAll();
    }

    @GetMapping("/report")
    public ValidationReport lastReport() {
        return validationFacade.lastReport();
    }

    @GetMapping("/repair-plan")
    public ValidationRepairPlan repairPlan() {
        return validationFacade.repairPlan();
    }

    @GetMapping("/summary")
    public ValidationSummary summary() {
        return validationFacade.summary();
    }

    @GetMapping("/next-issue")
    public ResponseEntity<ValidationWorkItem> nextIssue(
            @RequestParam String entityType,
            @RequestParam ValidationKind validationKind) {
        ValidationWorkItem workItem = validationFacade.nextIssue(entityType, validationKind);
        return workItem == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(workItem);
    }

    @GetMapping("/list-issue-context")
    public ListValidationIssueContext listIssueContext(
            @RequestParam String entityType,
            @RequestParam String ruleId,
            @RequestParam String groupKey,
            @RequestParam(required = false) Integer offset,
            @RequestParam(required = false) Integer limit) {
        return validationFacade.listIssueContext(entityType, ruleId, groupKey, offset, limit);
    }
}
