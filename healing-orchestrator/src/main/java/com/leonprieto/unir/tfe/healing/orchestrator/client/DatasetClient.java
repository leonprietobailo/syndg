package com.leonprieto.unir.tfe.healing.orchestrator.client;

import com.leonprieto.unir.tfe.healing.orchestrator.api.CompleteRepairSessionRequest;
import com.leonprieto.unir.tfe.healing.orchestrator.api.CreateRepairSessionRequest;
import com.leonprieto.unir.tfe.healing.orchestrator.api.IterationAuditRequest;
import com.leonprieto.unir.tfe.healing.orchestrator.api.RandomDatasetInitializationRequest;
import com.leonprieto.unir.tfe.healing.orchestrator.api.RandomDatasetInitializationResult;
import com.leonprieto.unir.tfe.healing.orchestrator.api.RepairOperationBatch;
import com.leonprieto.unir.tfe.healing.orchestrator.api.RepairResult;
import com.leonprieto.unir.tfe.healing.orchestrator.api.RepairSessionDto;
import com.leonprieto.unir.tfe.healing.orchestrator.api.ScopedRepairOperationBatch;
import com.leonprieto.unir.tfe.healing.orchestrator.api.ScopedRepairResult;
import com.leonprieto.unir.tfe.healing.orchestrator.config.HealingOrchestratorProperties;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationRepairPlan;
import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import com.leonprieto.unir.tfe.validation.core.ValidationWorkItem;
import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class DatasetClient {

    private final RestClient restClient;

    public DatasetClient(RestClient.Builder builder, HealingOrchestratorProperties properties) {
        this.restClient = builder.baseUrl(properties.getDatasetBaseUrl()).build();
    }

    public ValidationReport runValidation() {
        return restClient.post()
                .uri("/api/validation/run")
                .retrieve()
                .body(ValidationReport.class);
    }

    public ValidationReport getValidationReport() {
        return restClient.get()
                .uri("/api/validation/report")
                .retrieve()
                .body(ValidationReport.class);
    }

    public ValidationRepairPlan getRepairPlan() {
        return restClient.get()
                .uri("/api/validation/repair-plan")
                .retrieve()
                .body(ValidationRepairPlan.class);
    }

    public ValidationSummary getValidationSummary() {
        return restClient.get()
                .uri("/api/validation/summary")
                .retrieve()
                .body(ValidationSummary.class);
    }

    public ValidationWorkItem nextIssue(String entityType, ValidationKind validationKind) {
        return restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/validation/next-issue")
                        .queryParam("entityType", entityType)
                        .queryParam("validationKind", validationKind)
                        .build())
                .retrieve()
                .body(ValidationWorkItem.class);
    }

    public RepairSessionDto createSession(String notes) {
        return restClient.post()
                .uri("/api/repairs/sessions")
                .body(new CreateRepairSessionRequest(notes))
                .retrieve()
                .body(RepairSessionDto.class);
    }

    public RepairSessionDto completeSession(String sessionId, String status, int finalViolationCount) {
        return restClient.post()
                .uri("/api/repairs/sessions/{sessionId}/complete", sessionId)
                .body(new CompleteRepairSessionRequest(status, finalViolationCount))
                .retrieve()
                .body(RepairSessionDto.class);
    }

    public void recordIteration(IterationAuditRequest request) {
        restClient.post()
                .uri("/api/repairs/iterations")
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }

    public RepairResult applyOperations(RepairOperationBatch request) {
        return restClient.post()
                .uri("/api/repairs/operations/apply")
                .body(request)
                .retrieve()
                .body(RepairResult.class);
    }

    public ScopedRepairResult applyScopedOperations(ScopedRepairOperationBatch request) {
        return restClient.post()
                .uri("/api/repairs/operations/apply-scoped")
                .body(request)
                .retrieve()
                .body(ScopedRepairResult.class);
    }

    public Map<String, Object> getRecord(String entityType, Long entityId) {
        return restClient.get()
                .uri("/api/dataset/{entityType}/{entityId}", entityType, entityId)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
    }

    public List<Map<String, Object>> getDatasetMetadata() {
        return restClient.get()
                .uri("/api/dataset/metadata")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
    }

    public List<Map<String, Object>> findRecords(String entityType, String query, Integer limit) {
        return restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/dataset/{entityType}")
                        .queryParamIfPresent("query", java.util.Optional.ofNullable(query))
                        .queryParamIfPresent("limit", java.util.Optional.ofNullable(limit))
                        .build(entityType))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
    }

    public List<Map<String, Object>> getRecordsByIds(String entityType, List<Long> entityIds) {
        if (entityIds == null || entityIds.isEmpty()) {
            return List.of();
        }
        return restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/dataset/{entityType}/records/by-ids")
                        .queryParam("ids", entityIds.toArray())
                        .build(entityType))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
    }

    public RandomDatasetInitializationResult initializeRandomDataset(RandomDatasetInitializationRequest request) {
        return restClient.post()
                .uri("/api/dataset/initializations/random")
                .body(request)
                .retrieve()
                .body(RandomDatasetInitializationResult.class);
    }

    public Map<String, Object> getRepairLog(String sessionId) {
        return restClient.get()
                .uri("/api/repairs/sessions/{sessionId}/log", sessionId)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
    }
}
