package com.leonprieto.unir.tfe.healing.orchestrator.service;

import com.leonprieto.unir.tfe.healing.orchestrator.agent.AgentResponse;
import com.leonprieto.unir.tfe.healing.orchestrator.api.HealingRunResult;
import com.leonprieto.unir.tfe.healing.orchestrator.api.RepairSessionDto;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationRepairPhase;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import com.leonprieto.unir.tfe.validation.core.ValidationWorkItem;

public interface HealingRunProgressListener {

    HealingRunProgressListener NOOP = new HealingRunProgressListener() {
    };

    default void sessionStarted(RepairSessionDto session) {
    }

    default void iterationStarted(
            int iterationNumber,
            ValidationRepairPhase phase,
            ValidationKind validationKind,
            ValidationWorkItem workItem,
            ValidationSummary beforeSummary) {
    }

    default void iterationCompleted(
            int iterationNumber,
            ValidationRepairPhase phase,
            ValidationKind validationKind,
            ValidationWorkItem workItem,
            ValidationSummary afterSummary,
            AgentResponse agentResponse) {
    }

    default void completed(HealingRunResult result) {
    }
}
