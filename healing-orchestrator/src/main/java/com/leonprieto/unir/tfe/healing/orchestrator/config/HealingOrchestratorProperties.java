package com.leonprieto.unir.tfe.healing.orchestrator.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "healing")
public class HealingOrchestratorProperties {

    private String agent = "codex";
    private String datasetBaseUrl = "http://localhost:8080";
    private int maxIterations = 6;
    private int maxConsecutiveAgentFailures = 2;
    private int maxConsecutiveNoProgressIterations = 3;
    private String codexCommand = "codex";
    private String codexModel = "gpt-5.4-mini";
    private boolean codexBypassApprovalsAndSandbox = true;
    private String workingDirectory = ".";
    private Duration agentTimeout = Duration.ofMinutes(5);
    private Duration agentPostApplyGracePeriod = Duration.ofSeconds(10);
    private int agentMaxRawOutputCharacters = 200_000;

    public String getAgent() {
        return agent;
    }

    public void setAgent(String agent) {
        this.agent = agent;
    }

    public String getDatasetBaseUrl() {
        return datasetBaseUrl;
    }

    public void setDatasetBaseUrl(String datasetBaseUrl) {
        this.datasetBaseUrl = datasetBaseUrl;
    }

    public int getMaxIterations() {
        return maxIterations;
    }

    public void setMaxIterations(int maxIterations) {
        this.maxIterations = maxIterations;
    }

    public int getMaxConsecutiveAgentFailures() {
        return maxConsecutiveAgentFailures;
    }

    public void setMaxConsecutiveAgentFailures(int maxConsecutiveAgentFailures) {
        this.maxConsecutiveAgentFailures = maxConsecutiveAgentFailures;
    }

    public int getMaxConsecutiveNoProgressIterations() {
        return maxConsecutiveNoProgressIterations;
    }

    public void setMaxConsecutiveNoProgressIterations(int maxConsecutiveNoProgressIterations) {
        this.maxConsecutiveNoProgressIterations = maxConsecutiveNoProgressIterations;
    }

    public String getCodexCommand() {
        return codexCommand;
    }

    public void setCodexCommand(String codexCommand) {
        this.codexCommand = codexCommand;
    }

    public String getCodexModel() {
        return codexModel;
    }

    public void setCodexModel(String codexModel) {
        this.codexModel = codexModel;
    }

    public boolean isCodexBypassApprovalsAndSandbox() {
        return codexBypassApprovalsAndSandbox;
    }

    public void setCodexBypassApprovalsAndSandbox(boolean codexBypassApprovalsAndSandbox) {
        this.codexBypassApprovalsAndSandbox = codexBypassApprovalsAndSandbox;
    }

    public String getWorkingDirectory() {
        return workingDirectory;
    }

    public void setWorkingDirectory(String workingDirectory) {
        this.workingDirectory = workingDirectory;
    }

    public Duration getAgentTimeout() {
        return agentTimeout;
    }

    public void setAgentTimeout(Duration agentTimeout) {
        this.agentTimeout = agentTimeout;
    }

    public Duration getAgentPostApplyGracePeriod() {
        return agentPostApplyGracePeriod;
    }

    public void setAgentPostApplyGracePeriod(Duration agentPostApplyGracePeriod) {
        this.agentPostApplyGracePeriod = agentPostApplyGracePeriod;
    }

    public int getAgentMaxRawOutputCharacters() {
        return agentMaxRawOutputCharacters;
    }

    public void setAgentMaxRawOutputCharacters(int agentMaxRawOutputCharacters) {
        this.agentMaxRawOutputCharacters = agentMaxRawOutputCharacters;
    }
}
