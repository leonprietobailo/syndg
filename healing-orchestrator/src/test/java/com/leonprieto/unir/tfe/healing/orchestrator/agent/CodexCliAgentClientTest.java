package com.leonprieto.unir.tfe.healing.orchestrator.agent;

import static org.assertj.core.api.Assertions.assertThat;

import com.leonprieto.unir.tfe.healing.orchestrator.config.HealingOrchestratorProperties;
import org.junit.jupiter.api.Test;

class CodexCliAgentClientTest {

    @Test
    void bypassesApprovalsAndSandboxByDefaultForNonInteractiveMcpRuns() {
        HealingOrchestratorProperties properties = new HealingOrchestratorProperties();

        CodexCliAgentClient client = new CodexCliAgentClient(properties);

        assertThat(client.buildCommand())
                .contains("--dangerously-bypass-approvals-and-sandbox")
                .doesNotContain("--sandbox", "read-only");
    }

    @Test
    void canKeepReadOnlySandboxWhenBypassIsDisabled() {
        HealingOrchestratorProperties properties = new HealingOrchestratorProperties();
        properties.setCodexBypassApprovalsAndSandbox(false);

        CodexCliAgentClient client = new CodexCliAgentClient(properties);

        assertThat(client.buildCommand())
                .containsSequence("--sandbox", "read-only")
                .doesNotContain("--dangerously-bypass-approvals-and-sandbox");
    }

    @Test
    void detectsCompletedScopedRepairToolCallInStreamingOutput() {
        CodexCliAgentClient.ProcessOutput output = new CodexCliAgentClient.ProcessOutput(10_000);

        output.append("{\"type\":\"mcp_tool_call\",\"name\":\"dataset_get_record\",\"status\":\"completed\"}");

        assertThat(output.scopedRepairCompletedAt()).isZero();

        output.append("{\"type\":\"mcp_tool_call\",\"name\":\"dataset_apply_scoped_operations\",\"status\":\"completed\"}");

        assertThat(output.scopedRepairCompletedAt()).isPositive();
    }

    @Test
    void boundsStreamingOutputBuffer() {
        CodexCliAgentClient.ProcessOutput output = new CodexCliAgentClient.ProcessOutput(10_000);

        output.append("a".repeat(12_000));

        assertThat(output.value()).hasSize(10_000);
    }
}
