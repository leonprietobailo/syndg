package com.leonprieto.unir.tfe.healing.orchestrator.agent;

public interface AgentClient {

    AgentResponse execute(AgentRequest request);
}
