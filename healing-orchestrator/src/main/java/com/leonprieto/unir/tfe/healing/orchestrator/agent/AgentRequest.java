package com.leonprieto.unir.tfe.healing.orchestrator.agent;

import com.leonprieto.unir.tfe.validation.core.ValidationRepairPhase;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import com.leonprieto.unir.tfe.validation.core.ValidationWorkItem;

public record AgentRequest(
        String sessionId,
        int iterationNumber,
        ValidationRepairPhase phase,
        ValidationWorkItem workItem,
        ValidationSummary summary,
        String prompt) {
}
