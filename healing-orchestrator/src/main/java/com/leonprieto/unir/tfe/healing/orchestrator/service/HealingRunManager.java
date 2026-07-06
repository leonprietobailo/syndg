package com.leonprieto.unir.tfe.healing.orchestrator.service;

import com.leonprieto.unir.tfe.healing.orchestrator.agent.AgentResponse;
import com.leonprieto.unir.tfe.healing.orchestrator.api.HealingRunRequest;
import com.leonprieto.unir.tfe.healing.orchestrator.api.HealingRunResult;
import com.leonprieto.unir.tfe.healing.orchestrator.api.HealingRunStatusDto;
import com.leonprieto.unir.tfe.healing.orchestrator.api.RepairSessionDto;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationRepairPhase;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import com.leonprieto.unir.tfe.validation.core.ValidationWorkItem;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Service;

@Service
public class HealingRunManager {

    private final HealingOrchestratorService orchestratorService;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "healing-run-worker");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<String, MutableRunStatus> runs = new ConcurrentHashMap<>();

    private MutableRunStatus currentRun;

    public HealingRunManager(HealingOrchestratorService orchestratorService) {
        this.orchestratorService = orchestratorService;
    }

    public HealingRunStatusDto start(HealingRunRequest request) {
        String notes = request == null ? null : request.notes();
        MutableRunStatus run = new MutableRunStatus(UUID.randomUUID().toString(), Instant.now());
        synchronized (this) {
            if (currentRun != null && currentRun.isRunning()) {
                throw new HealingRunAlreadyRunningException("A healing run is already running: " + currentRun.runId());
            }
            currentRun = run;
            runs.put(run.runId(), run);
        }
        executor.submit(() -> execute(run, notes));
        return run.snapshot();
    }

    public synchronized HealingRunStatusDto current() {
        return currentRun == null ? null : currentRun.snapshot();
    }

    public synchronized boolean isCurrentRunRunning() {
        return currentRun != null && currentRun.isRunning();
    }

    public synchronized void clearCurrentIfNotRunning() {
        if (currentRun != null && !currentRun.isRunning()) {
            currentRun = null;
        }
    }

    public HealingRunStatusDto get(String runId) {
        MutableRunStatus run = runs.get(runId);
        if (run == null) {
            throw new HealingRunNotFoundException("Healing run not found: " + runId);
        }
        return run.snapshot();
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }

    private void execute(MutableRunStatus run, String notes) {
        try {
            orchestratorService.run(notes, run);
        } catch (RuntimeException ex) {
            run.failed(ex);
        }
    }

    private static final class MutableRunStatus implements HealingRunProgressListener {

        private final String runId;
        private final Instant startedAt;

        private String status = "RUNNING";
        private String sessionId;
        private Instant completedAt;
        private int iterations;
        private String currentEntityType;
        private ValidationKind currentValidationKind;
        private String currentWorkItemId;
        private ValidationSummary finalSummary;
        private List<String> stopReasons = List.of();
        private String lastError;

        private MutableRunStatus(String runId, Instant startedAt) {
            this.runId = runId;
            this.startedAt = startedAt;
        }

        private String runId() {
            return runId;
        }

        private synchronized boolean isRunning() {
            return "RUNNING".equals(status);
        }

        @Override
        public synchronized void sessionStarted(RepairSessionDto session) {
            sessionId = session == null ? null : session.id();
        }

        @Override
        public synchronized void iterationStarted(
                int iterationNumber,
                ValidationRepairPhase phase,
                ValidationKind validationKind,
                ValidationWorkItem workItem,
                ValidationSummary beforeSummary) {
            iterations = iterationNumber;
            currentEntityType = phase == null ? null : phase.entityType();
            currentValidationKind = validationKind;
            currentWorkItemId = workItem == null ? null : workItem.workItemId();
        }

        @Override
        public synchronized void iterationCompleted(
                int iterationNumber,
                ValidationRepairPhase phase,
                ValidationKind validationKind,
                ValidationWorkItem workItem,
                ValidationSummary afterSummary,
                AgentResponse agentResponse) {
            iterations = iterationNumber;
            finalSummary = afterSummary;
            if (agentResponse != null && !agentResponse.success()) {
                lastError = agentResponse.summary();
            } else {
                lastError = null;
            }
        }

        @Override
        public synchronized void completed(HealingRunResult result) {
            status = result.status();
            sessionId = result.sessionId();
            iterations = result.iterations();
            finalSummary = result.finalSummary();
            stopReasons = result.stopReasons();
            if ("HEALED".equals(result.status())) {
                lastError = null;
            }
            completedAt = Instant.now();
        }

        private synchronized void failed(RuntimeException ex) {
            status = "FAILED";
            lastError = ex.getMessage();
            completedAt = Instant.now();
            List<String> reasons = new ArrayList<>(stopReasons);
            reasons.add(ex.getMessage());
            stopReasons = reasons;
        }

        private synchronized HealingRunStatusDto snapshot() {
            Instant end = completedAt == null ? Instant.now() : completedAt;
            return new HealingRunStatusDto(
                    runId,
                    status,
                    sessionId,
                    startedAt,
                    completedAt,
                    Duration.between(startedAt, end).toMillis(),
                    iterations,
                    currentEntityType,
                    currentValidationKind,
                    currentWorkItemId,
                    finalSummary,
                    stopReasons,
                    lastError);
        }
    }
}
