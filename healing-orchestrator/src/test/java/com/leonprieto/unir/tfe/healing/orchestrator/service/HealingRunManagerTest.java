package com.leonprieto.unir.tfe.healing.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.leonprieto.unir.tfe.healing.orchestrator.agent.AgentResponse;
import com.leonprieto.unir.tfe.healing.orchestrator.api.HealingRunRequest;
import com.leonprieto.unir.tfe.healing.orchestrator.api.HealingRunResult;
import com.leonprieto.unir.tfe.healing.orchestrator.api.HealingRunStatusDto;
import com.leonprieto.unir.tfe.healing.orchestrator.api.RepairSessionDto;
import com.leonprieto.unir.tfe.validation.core.Severity;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationRepairPhase;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import com.leonprieto.unir.tfe.validation.core.ValidationTarget;
import com.leonprieto.unir.tfe.validation.core.ValidationWorkItem;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class HealingRunManagerTest {

    @Mock
    private HealingOrchestratorService orchestratorService;

    private HealingRunManager manager;

    @AfterEach
    void shutdown() {
        if (manager != null) {
            manager.shutdown();
        }
    }

    @Test
    void startsRunTracksProgressAndBlocksConcurrentRuns() throws Exception {
        manager = new HealingRunManager(orchestratorService);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        ValidationSummary before = summary(false, 2);
        ValidationSummary after = summary(true, 0);
        ValidationRepairPhase phase = new ValidationRepairPhase(
                "Customer", List.of(), List.of(ValidationKind.ENTITY));
        ValidationWorkItem workItem = workItem();

        when(orchestratorService.run(eq("notes"), any(HealingRunProgressListener.class)))
                .thenAnswer(invocation -> {
                    HealingRunProgressListener listener = invocation.getArgument(1);
                    listener.sessionStarted(new RepairSessionDto(
                            "session-1", "RUNNING", Instant.now(), null, 2, null, "notes"));
                    listener.iterationStarted(1, phase, ValidationKind.ENTITY, workItem, before);
                    started.countDown();
                    release.await(2, TimeUnit.SECONDS);
                    listener.iterationCompleted(1, phase, ValidationKind.ENTITY, workItem, after,
                            new AgentResponse(true, "fixed", "{}"));
                    HealingRunResult result = new HealingRunResult(
                            "session-1", "HEALED", 1, after, List.of("All validations passed"));
                    listener.completed(result);
                    return result;
                });

        HealingRunStatusDto created = manager.start(new HealingRunRequest("notes"));

        assertThat(created.status()).isEqualTo("RUNNING");
        assertThat(started.await(2, TimeUnit.SECONDS)).isTrue();
        HealingRunStatusDto running = manager.current();
        assertThat(running.sessionId()).isEqualTo("session-1");
        assertThat(running.currentEntityType()).isEqualTo("Customer");
        assertThat(running.currentValidationKind()).isEqualTo(ValidationKind.ENTITY);
        assertThat(running.currentWorkItemId()).isEqualTo("work-item-1");
        assertThat(manager.isCurrentRunRunning()).isTrue();
        manager.clearCurrentIfNotRunning();
        assertThat(manager.current()).isNotNull();
        assertThatThrownBy(() -> manager.start(new HealingRunRequest("second")))
                .isInstanceOf(HealingRunAlreadyRunningException.class);

        release.countDown();
        HealingRunStatusDto completed = waitForStatus("HEALED");
        assertThat(completed.iterations()).isEqualTo(1);
        assertThat(completed.finalSummary().valid()).isTrue();
        assertThat(completed.completedAt()).isNotNull();
        assertThat(manager.isCurrentRunRunning()).isFalse();
        manager.clearCurrentIfNotRunning();
        assertThat(manager.current()).isNull();
    }

    @Test
    void recordsFailureWhenAsyncExecutionThrows() {
        manager = new HealingRunManager(orchestratorService);
        when(orchestratorService.run(eq("broken"), any(HealingRunProgressListener.class)))
                .thenThrow(new IllegalStateException("dataset service is down"));

        HealingRunStatusDto created = manager.start(new HealingRunRequest("broken"));

        assertThat(created.status()).isEqualTo("RUNNING");
        HealingRunStatusDto failed = waitForStatus("FAILED");
        assertThat(failed.lastError()).isEqualTo("dataset service is down");
        assertThat(failed.completedAt()).isNotNull();
    }

    private HealingRunStatusDto waitForStatus(String status) {
        AssertionError lastError = null;
        for (int attempt = 0; attempt < 100; attempt++) {
            HealingRunStatusDto current = manager.current();
            if (current != null && status.equals(current.status())) {
                return current;
            }
            try {
                Thread.sleep(20);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new AssertionError(ex);
            }
            lastError = new AssertionError("Run did not reach status " + status);
        }
        throw lastError;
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

    private ValidationWorkItem workItem() {
        return new ValidationWorkItem(
                "work-item-1",
                new ValidationTarget("Customer", ValidationKind.ENTITY, "CUSTOMER_EMAIL_REQUIRED", "1", ""),
                Severity.ERROR,
                "email",
                "",
                "Customer has no email.",
                "Set a valid email.",
                1,
                List.of("1"),
                List.of("violation-1"),
                false);
    }
}
