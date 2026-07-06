package com.leonprieto.unir.tfe.healing.orchestrator.controller;

import com.leonprieto.unir.tfe.healing.orchestrator.api.RandomDatasetInitializationRequest;
import com.leonprieto.unir.tfe.healing.orchestrator.api.RandomDatasetInitializationResult;
import com.leonprieto.unir.tfe.healing.orchestrator.client.DatasetClient;
import com.leonprieto.unir.tfe.healing.orchestrator.service.HealingRunAlreadyRunningException;
import com.leonprieto.unir.tfe.healing.orchestrator.service.HealingRunManager;
import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DatasetClient datasetClient;
    private final HealingRunManager runManager;

    public DashboardController(DatasetClient datasetClient, HealingRunManager runManager) {
        this.datasetClient = datasetClient;
        this.runManager = runManager;
    }

    @GetMapping("/dataset/metadata")
    public List<Map<String, Object>> metadata() {
        return datasetClient.getDatasetMetadata();
    }

    @GetMapping("/dataset/{entityType}")
    public List<Map<String, Object>> records(
            @PathVariable String entityType,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Integer limit) {
        return datasetClient.findRecords(entityType, query, limit);
    }

    @PostMapping("/dataset/initializations/random")
    public RandomDatasetInitializationResult initializeRandomDataset(
            @RequestBody RandomDatasetInitializationRequest request) {
        if (runManager.isCurrentRunRunning()) {
            throw new HealingRunAlreadyRunningException("Cannot initialize dataset while a healing run is running");
        }
        RandomDatasetInitializationResult result = datasetClient.initializeRandomDataset(request);
        runManager.clearCurrentIfNotRunning();
        return result;
    }

    @GetMapping("/validation/summary")
    public ValidationSummary summary() {
        return datasetClient.getValidationSummary();
    }

    @GetMapping("/validation/report")
    public ValidationReport report() {
        return datasetClient.getValidationReport();
    }

    @GetMapping("/repairs/sessions/{sessionId}/log")
    public Map<String, Object> repairLog(@PathVariable String sessionId) {
        return datasetClient.getRepairLog(sessionId);
    }
}
