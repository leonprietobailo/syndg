package com.leonprieto.unir.tfe.healing.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.leonprieto.unir.tfe.healing.orchestrator.agent.AgentClient;
import com.leonprieto.unir.tfe.healing.orchestrator.agent.AgentResponse;
import com.leonprieto.unir.tfe.healing.orchestrator.api.HealingRunResult;
import com.leonprieto.unir.tfe.healing.orchestrator.api.RepairSessionDto;
import com.leonprieto.unir.tfe.healing.orchestrator.client.DatasetClient;
import com.leonprieto.unir.tfe.healing.orchestrator.config.HealingOrchestratorProperties;
import com.leonprieto.unir.tfe.healing.orchestrator.prompt.HealingPromptFactory;
import com.leonprieto.unir.tfe.validation.core.Severity;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationRepairPhase;
import com.leonprieto.unir.tfe.validation.core.ValidationRepairPlan;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import com.leonprieto.unir.tfe.validation.core.ValidationTarget;
import com.leonprieto.unir.tfe.validation.core.ValidationWorkItem;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class HealingOrchestratorServiceTest {

    @Mock
    private DatasetClient datasetClient;

    @Mock
    private AgentClient agentClient;

    @Test
    void stopsAsHealedAfterAgentImprovesDatasetToValid() {
        HealingOrchestratorProperties properties = new HealingOrchestratorProperties();
        properties.setMaxIterations(3);
        HealingPromptFactory promptFactory = new HealingPromptFactory(new ObjectMapper().findAndRegisterModules());
        HealingOrchestratorService service = new HealingOrchestratorService(
                datasetClient, agentClient, promptFactory, properties);
        RepairSessionDto session = new RepairSessionDto("session-1", "RUNNING", Instant.now(),
                null, 1, null, "test");
        ValidationSummary invalid = summary(false, 1);
        ValidationSummary valid = summary(true, 0);
        ValidationWorkItem workItem = workItem("Customer", ValidationKind.ENTITY, "CUSTOMER_EMAIL_REQUIRED", "1");

        when(datasetClient.createSession("test")).thenReturn(session);
        when(datasetClient.getRepairPlan()).thenReturn(repairPlan());
        when(datasetClient.getValidationSummary()).thenReturn(invalid, valid);
        when(datasetClient.nextIssue("Customer", ValidationKind.ENTITY)).thenReturn(workItem);
        when(agentClient.execute(any())).thenReturn(new AgentResponse(true, "fixed", "{}"));

        HealingRunResult result = service.run("test");

        assertThat(result.status()).isEqualTo("HEALED");
        assertThat(result.iterations()).isEqualTo(1);
        assertThat(result.finalSummary().valid()).isTrue();
        verify(datasetClient).completeSession(eq("session-1"), eq("HEALED"), eq(0));
        verify(datasetClient).recordIteration(any());
    }

    @Test
    void notifiesProgressListenerDuringRun() {
        HealingOrchestratorProperties properties = new HealingOrchestratorProperties();
        properties.setMaxIterations(3);
        HealingPromptFactory promptFactory = new HealingPromptFactory(new ObjectMapper().findAndRegisterModules());
        HealingOrchestratorService service = new HealingOrchestratorService(
                datasetClient, agentClient, promptFactory, properties);
        RepairSessionDto session = new RepairSessionDto("session-1", "RUNNING", Instant.now(),
                null, 1, null, "test");
        ValidationSummary invalid = summary(false, 1);
        ValidationSummary valid = summary(true, 0);
        ValidationWorkItem workItem = workItem("Customer", ValidationKind.ENTITY, "CUSTOMER_EMAIL_REQUIRED", "1");
        RecordingProgressListener listener = new RecordingProgressListener();

        when(datasetClient.createSession("test")).thenReturn(session);
        when(datasetClient.getRepairPlan()).thenReturn(repairPlan());
        when(datasetClient.getValidationSummary()).thenReturn(invalid, valid);
        when(datasetClient.nextIssue("Customer", ValidationKind.ENTITY)).thenReturn(workItem);
        when(agentClient.execute(any())).thenReturn(new AgentResponse(true, "fixed", "{}"));

        HealingRunResult result = service.run("test", listener);

        assertThat(result.status()).isEqualTo("HEALED");
        assertThat(listener.sessionId).isEqualTo("session-1");
        assertThat(listener.startedIteration).isEqualTo(1);
        assertThat(listener.currentEntityType).isEqualTo("Customer");
        assertThat(listener.currentValidationKind).isEqualTo(ValidationKind.ENTITY);
        assertThat(listener.currentWorkItemId).isEqualTo("work-item-1");
        assertThat(listener.completedResult.status()).isEqualTo("HEALED");
        assertThat(listener.afterSummary.valid()).isTrue();
    }

    @Test
    void traversesDependencyOrderWithEntityBeforeList() {
        HealingOrchestratorProperties properties = new HealingOrchestratorProperties();
        properties.setMaxIterations(3);
        HealingPromptFactory promptFactory = new HealingPromptFactory(new ObjectMapper().findAndRegisterModules());
        HealingOrchestratorService service = new HealingOrchestratorService(
                datasetClient, agentClient, promptFactory, properties);
        RepairSessionDto session = new RepairSessionDto("session-1", "RUNNING", Instant.now(),
                null, 1, null, "test");

        when(datasetClient.createSession("test")).thenReturn(session);
        when(datasetClient.getRepairPlan()).thenReturn(repairPlan());
        when(datasetClient.getValidationSummary()).thenReturn(summary(false, 1), summary(true, 0));

        HealingRunResult result = service.run("test");

        assertThat(result.status()).isEqualTo("HEALED");
        assertThat(result.iterations()).isZero();
        InOrder inOrder = inOrder(datasetClient);
        inOrder.verify(datasetClient).nextIssue("Customer", ValidationKind.ENTITY);
        inOrder.verify(datasetClient).nextIssue("Customer", ValidationKind.LIST);
        inOrder.verify(datasetClient).nextIssue("Product", ValidationKind.ENTITY);
        inOrder.verify(datasetClient).nextIssue("Product", ValidationKind.LIST);
        inOrder.verify(datasetClient).nextIssue("Order", ValidationKind.ENTITY);
        inOrder.verify(datasetClient).nextIssue("Order", ValidationKind.LIST);
        inOrder.verify(datasetClient).nextIssue("OrderLine", ValidationKind.ENTITY);
        inOrder.verify(datasetClient).nextIssue("OrderLine", ValidationKind.LIST);
    }

    @Test
    void retriesAfterSuccessfulAgentRunWithNoValidationProgress() {
        HealingOrchestratorProperties properties = new HealingOrchestratorProperties();
        properties.setMaxIterations(3);
        properties.setMaxConsecutiveNoProgressIterations(2);
        HealingPromptFactory promptFactory = new HealingPromptFactory(new ObjectMapper().findAndRegisterModules());
        HealingOrchestratorService service = new HealingOrchestratorService(
                datasetClient, agentClient, promptFactory, properties);
        RepairSessionDto session = new RepairSessionDto("session-1", "RUNNING", Instant.now(),
                null, 2, null, "test");
        ValidationSummary invalid = summary(false, 1);
        ValidationSummary valid = summary(true, 0);
        ValidationWorkItem workItem = workItem("Customer", ValidationKind.ENTITY, "CUSTOMER_EMAIL_REQUIRED", "1");

        when(datasetClient.createSession("test")).thenReturn(session);
        when(datasetClient.getRepairPlan()).thenReturn(new ValidationRepairPlan(List.of(
                new ValidationRepairPhase("Customer", List.of(), List.of(ValidationKind.ENTITY)))));
        when(datasetClient.getValidationSummary()).thenReturn(invalid, invalid, valid);
        when(datasetClient.nextIssue("Customer", ValidationKind.ENTITY)).thenReturn(workItem, workItem);
        when(agentClient.execute(any()))
                .thenReturn(new AgentResponse(true, "rolled back", "{}"))
                .thenReturn(new AgentResponse(true, "fixed", "{}"));

        HealingRunResult result = service.run("test");

        assertThat(result.status()).isEqualTo("HEALED");
        assertThat(result.iterations()).isEqualTo(2);
        verify(datasetClient).completeSession(eq("session-1"), eq("HEALED"), eq(0));
    }

    private ValidationRepairPlan repairPlan() {
        return new ValidationRepairPlan(List.of(
                new ValidationRepairPhase("Customer", List.of(), List.of(ValidationKind.ENTITY, ValidationKind.LIST)),
                new ValidationRepairPhase("Product", List.of(), List.of(ValidationKind.ENTITY, ValidationKind.LIST)),
                new ValidationRepairPhase("Order", List.of("Customer"), List.of(ValidationKind.ENTITY, ValidationKind.LIST)),
                new ValidationRepairPhase("OrderLine", List.of("Order", "Product"), List.of(ValidationKind.ENTITY, ValidationKind.LIST))));
    }

    private ValidationSummary summary(boolean valid, int totalViolations) {
        return new ValidationSummary(
                Instant.now(),
                valid,
                totalViolations,
                valid ? 0 : totalViolations,
                valid ? "" : "fingerprint-" + totalViolations,
                valid ? Map.of() : Map.of(Severity.ERROR, (long) totalViolations),
                valid ? Map.of() : Map.of("Customer", (long) totalViolations),
                valid ? Map.of() : Map.of(ValidationKind.ENTITY, (long) totalViolations));
    }

    private ValidationWorkItem workItem(String entityType, ValidationKind validationKind, String ruleId, String entityId) {
        return new ValidationWorkItem(
                "work-item-1",
                new ValidationTarget(entityType, validationKind, ruleId, entityId, ""),
                Severity.ERROR,
                "email",
                "",
                "Customer has no email.",
                "Set a valid email.",
                1,
                List.of(entityId),
                List.of("violation-1"),
                false);
    }

    private static final class RecordingProgressListener implements HealingRunProgressListener {

        private String sessionId;
        private int startedIteration;
        private String currentEntityType;
        private ValidationKind currentValidationKind;
        private String currentWorkItemId;
        private ValidationSummary afterSummary;
        private HealingRunResult completedResult;

        @Override
        public void sessionStarted(RepairSessionDto session) {
            sessionId = session.id();
        }

        @Override
        public void iterationStarted(
                int iterationNumber,
                ValidationRepairPhase phase,
                ValidationKind validationKind,
                ValidationWorkItem workItem,
                ValidationSummary beforeSummary) {
            startedIteration = iterationNumber;
            currentEntityType = phase.entityType();
            currentValidationKind = validationKind;
            currentWorkItemId = workItem.workItemId();
        }

        @Override
        public void iterationCompleted(
                int iterationNumber,
                ValidationRepairPhase phase,
                ValidationKind validationKind,
                ValidationWorkItem workItem,
                ValidationSummary afterSummary,
                AgentResponse agentResponse) {
            this.afterSummary = afterSummary;
        }

        @Override
        public void completed(HealingRunResult result) {
            completedResult = result;
        }
    }
}
