package com.leonprieto.unir.tfe.healing.orchestrator.service;

import com.leonprieto.unir.tfe.healing.orchestrator.agent.AgentClient;
import com.leonprieto.unir.tfe.healing.orchestrator.agent.AgentRequest;
import com.leonprieto.unir.tfe.healing.orchestrator.agent.AgentResponse;
import com.leonprieto.unir.tfe.healing.orchestrator.api.HealingRunResult;
import com.leonprieto.unir.tfe.healing.orchestrator.api.IterationAuditRequest;
import com.leonprieto.unir.tfe.healing.orchestrator.api.RepairSessionDto;
import com.leonprieto.unir.tfe.healing.orchestrator.client.DatasetClient;
import com.leonprieto.unir.tfe.healing.orchestrator.config.HealingOrchestratorProperties;
import com.leonprieto.unir.tfe.healing.orchestrator.prompt.HealingPromptFactory;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationRepairPhase;
import com.leonprieto.unir.tfe.validation.core.ValidationRepairPlan;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import com.leonprieto.unir.tfe.validation.core.ValidationWorkItem;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class HealingOrchestratorService {

    private static final Logger log = LoggerFactory.getLogger(HealingOrchestratorService.class);

    private final DatasetClient datasetClient;
    private final AgentClient agentClient;
    private final HealingPromptFactory promptFactory;
    private final HealingOrchestratorProperties properties;

    public HealingOrchestratorService(
            DatasetClient datasetClient,
            AgentClient agentClient,
            HealingPromptFactory promptFactory,
            HealingOrchestratorProperties properties) {
        this.datasetClient = datasetClient;
        this.agentClient = agentClient;
        this.promptFactory = promptFactory;
        this.properties = properties;
    }

    public HealingRunResult run(String notes) {
        return run(notes, HealingRunProgressListener.NOOP);
    }

    public HealingRunResult run(String notes, HealingRunProgressListener progressListener) {
        HealingRunProgressListener listener = progressListener == null
                ? HealingRunProgressListener.NOOP
                : progressListener;
        RepairSessionDto session = datasetClient.createSession(notes);
        listener.sessionStarted(session);
        log.info("Created repair session={} notes={}", session.id(), notes);
        List<String> stopReasons = new ArrayList<>();
        Set<String> seenWorkItems = new HashSet<>();
        int consecutiveAgentFailures = 0;
        int consecutiveNoProgress = 0;
        int iterations = 0;
        ValidationRepairPlan repairPlan = datasetClient.getRepairPlan();
        ValidationSummary finalSummary = datasetClient.getValidationSummary();
        log.info("Initial validation summary for session={} totalViolations={} blockingViolations={} fingerprint={}",
                session.id(),
                finalSummary.totalViolations(),
                finalSummary.blockingViolations(),
                finalSummary.fingerprint());

        if (finalSummary.valid()) {
            datasetClient.completeSession(session.id(), "HEALED", finalSummary.totalViolations());
            log.info("Session={} completed immediately: dataset already valid", session.id());
            HealingRunResult result = new HealingRunResult(
                    session.id(), "HEALED", iterations, finalSummary, List.of("Dataset was already valid"));
            listener.completed(result);
            return result;
        }

        boolean stopped = false;
        while (iterations < properties.getMaxIterations() && !finalSummary.valid() && !stopped) {
            boolean foundIssueInPass = false;
            for (ValidationRepairPhase phase : repairPlan.phases()) {
                for (ValidationKind validationKind : phase.validationKinds()) {
                    while (iterations < properties.getMaxIterations() && !finalSummary.valid()) {
                        ValidationWorkItem workItem = datasetClient.nextIssue(phase.entityType(), validationKind);
                        if (workItem == null) {
                            log.debug("No scoped issue for session={} entityType={} validationKind={}",
                                    session.id(), phase.entityType(), validationKind);
                            break;
                        }
                        foundIssueInPass = true;
                        String workItemKey = scopedKey(phase, validationKind, workItem);
                        if (!seenWorkItems.add(workItemKey) && consecutiveAgentFailures == 0 && consecutiveNoProgress == 0) {
                            stopReasons.add("Scoped validation work item repeated before iteration " + (iterations + 1));
                            log.warn("Stopping session={} because scoped work item repeated: {}", session.id(), workItemKey);
                            stopped = true;
                            break;
                        }

                        iterations++;
                        ValidationSummary before = finalSummary;
                        listener.iterationStarted(iterations, phase, validationKind, workItem, before);
                        log.info("Starting healing iteration={} session={} entityType={} validationKind={} workItemId={} beforeViolations={} consecutiveAgentFailures={}",
                                iterations,
                                session.id(),
                                phase.entityType(),
                                validationKind,
                                workItem.workItemId(),
                                before.totalViolations(),
                                consecutiveAgentFailures);

                        String prompt = promptFactory.buildPrompt(session.id(), iterations, phase, workItem, before);
                        AgentResponse response = agentClient.execute(new AgentRequest(
                                session.id(), iterations, phase, workItem, before, prompt));
                        ValidationSummary after = datasetClient.getValidationSummary();
                        finalSummary = after;
                        log.info("Finished healing iteration={} session={} agentSuccess={} beforeViolations={} afterViolations={} agentSummary={}",
                                iterations,
                                session.id(),
                                response.success(),
                                before.totalViolations(),
                                after.totalViolations(),
                                response.summary());
                        log.debug("Agent raw output tail session={} iteration={}: {}",
                                session.id(),
                                iterations,
                                tail(response.rawOutput(), 6000));

                        datasetClient.recordIteration(new IterationAuditRequest(
                                session.id(),
                                iterations,
                                response.success() ? "AGENT_COMPLETED" : "AGENT_FAILED",
                                phase.entityType(),
                                validationKind,
                                workItem.workItemId(),
                                promptFactory.summarizePrompt(prompt
                                        + "\n\nAgent summary: " + response.summary()
                                        + "\n\nAgent raw output tail:\n" + tail(response.rawOutput(), 6000)),
                                before,
                                after));
                        listener.iterationCompleted(iterations, phase, validationKind, workItem, after, response);

                        if (after.valid()) {
                            stopReasons.add("All validations passed");
                            datasetClient.completeSession(session.id(), "HEALED", after.totalViolations());
                            log.info("Session={} healed after iterations={}", session.id(), iterations);
                            HealingRunResult result = new HealingRunResult(
                                    session.id(), "HEALED", iterations, after, stopReasons);
                            listener.completed(result);
                            return result;
                        }

                        if (!response.success()) {
                            consecutiveAgentFailures++;
                            consecutiveNoProgress = 0;
                            stopReasons.add(response.summary());
                            if (consecutiveAgentFailures >= properties.getMaxConsecutiveAgentFailures()) {
                                stopReasons.add("Agent failed " + consecutiveAgentFailures + " consecutive times");
                                log.warn("Stopping session={} after {} consecutive agent failures",
                                        session.id(), consecutiveAgentFailures);
                                stopped = true;
                                break;
                            }
                        } else if (!hasValidationProgress(before, after)) {
                            consecutiveNoProgress++;
                            consecutiveAgentFailures = 0;
                            if (consecutiveNoProgress >= properties.getMaxConsecutiveNoProgressIterations()) {
                                stopReasons.add("No validation progress after iteration " + iterations);
                                stopReasons.add("No validation progress for " + consecutiveNoProgress + " consecutive iterations");
                                log.warn("Stopping session={} after {} consecutive no-progress iterations",
                                        session.id(), consecutiveNoProgress);
                                stopped = true;
                                break;
                            }
                            log.warn("Continuing session={} after no-progress iteration={} beforeViolations={} afterViolations={} consecutiveNoProgress={}",
                                    session.id(),
                                    iterations,
                                    before.totalViolations(),
                                    after.totalViolations(),
                                    consecutiveNoProgress);
                        } else {
                            consecutiveAgentFailures = 0;
                            consecutiveNoProgress = 0;
                        }
                    }
                    if (stopped || finalSummary.valid() || iterations >= properties.getMaxIterations()) {
                        break;
                    }
                }
                if (stopped || finalSummary.valid() || iterations >= properties.getMaxIterations()) {
                    break;
                }
            }

            if (!stopped && !finalSummary.valid() && !foundIssueInPass) {
                finalSummary = datasetClient.getValidationSummary();
                if (!finalSummary.valid()) {
                    stopReasons.add("No scoped validation issue found, but compact summary still reports violations");
                    log.warn("Stopping session={} because no scoped issue was found while summary remains invalid", session.id());
                    stopped = true;
                }
            }
        }

        if (iterations >= properties.getMaxIterations()) {
            stopReasons.add("Reached maxIterations=" + properties.getMaxIterations());
            log.warn("Session={} reached maxIterations={}", session.id(), properties.getMaxIterations());
        }
        String status = finalSummary.valid() ? "HEALED" : "STOPPED";
        datasetClient.completeSession(session.id(), status, finalSummary.totalViolations());
        log.info("Session={} completed status={} iterations={} finalViolations={} stopReasons={}",
                session.id(), status, iterations, finalSummary.totalViolations(), stopReasons);
        HealingRunResult result = new HealingRunResult(session.id(), status, iterations, finalSummary, stopReasons);
        listener.completed(result);
        return result;
    }

    private String scopedKey(ValidationRepairPhase phase, ValidationKind validationKind, ValidationWorkItem workItem) {
        return phase.entityType() + ":" + validationKind + ":" + workItem.workItemId() + ":" + workItem.affectedCount();
    }

    private boolean hasValidationProgress(ValidationSummary before, ValidationSummary after) {
        return after.valid()
                || after.totalViolations() < before.totalViolations()
                || !after.fingerprint().equals(before.fingerprint());
    }

    private String tail(String value, int maxCharacters) {
        if (value == null || value.length() <= maxCharacters) {
            return value == null ? "" : value;
        }
        return value.substring(value.length() - maxCharacters);
    }
}
