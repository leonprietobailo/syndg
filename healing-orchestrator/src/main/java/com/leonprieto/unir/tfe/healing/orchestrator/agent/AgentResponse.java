package com.leonprieto.unir.tfe.healing.orchestrator.agent;

public record AgentResponse(boolean success, String summary, String rawOutput) {
}
