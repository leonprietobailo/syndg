package com.leonprieto.unir.tfe.healing.orchestrator.agent;

import com.leonprieto.unir.tfe.healing.orchestrator.config.HealingOrchestratorProperties;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "healing.agent", havingValue = "codex", matchIfMissing = true)
public class CodexCliAgentClient implements AgentClient {

    private static final Logger log = LoggerFactory.getLogger(CodexCliAgentClient.class);
    private static final Pattern JSON_ERROR_MESSAGE = Pattern.compile("\\\\?\"message\\\\?\"\\s*:\\s*\\\\?\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)");
    private static final long WAIT_POLL_MILLIS = 250;

    private final HealingOrchestratorProperties properties;

    public CodexCliAgentClient(HealingOrchestratorProperties properties) {
        this.properties = properties;
    }

    @Override
    public AgentResponse execute(AgentRequest request) {
        List<String> command = buildCommand();

        File workingDirectory = new File(properties.getWorkingDirectory());
        log.info("Starting Codex CLI for session={} iteration={} model={} cwd={} timeout={}",
                request.sessionId(),
                request.iterationNumber(),
                properties.getCodexModel(),
                workingDirectory.getAbsolutePath(),
                properties.getAgentTimeout());
        log.debug("Codex command: {}", printableCommand(command));
        log.debug("Codex prompt preview: {}", tail(request.prompt(), 2000));

        ProcessBuilder processBuilder = new ProcessBuilder(command)
                .directory(workingDirectory)
                .redirectErrorStream(true);
        try {
            Process process = processBuilder.start();
            long startedAt = System.nanoTime();
            ProcessOutput output = new ProcessOutput(properties.getAgentMaxRawOutputCharacters());
            CompletableFuture<Void> outputReader = CompletableFuture.runAsync(
                    () -> readOutput(process.getInputStream(), output));
            process.getOutputStream().write(request.prompt().getBytes(StandardCharsets.UTF_8));
            process.getOutputStream().close();

            boolean finished = waitForProcessOrCompletedScopedRepair(process, output, startedAt);
            if (!finished) {
                process.destroyForcibly();
                log.warn("Codex CLI timed out for session={} iteration={} after {}. Partial output tail: {}",
                        request.sessionId(),
                        request.iterationNumber(),
                        properties.getAgentTimeout(),
                        tail(output.value(), 2000));
                return new AgentResponse(false, "Codex CLI timed out", output.value());
            }
            boolean stoppedAfterScopedRepair = process.isAlive();
            if (stoppedAfterScopedRepair) {
                process.destroyForcibly();
                process.waitFor(2, TimeUnit.SECONDS);
            }
            outputReader.join();
            String rawOutput = output.value();
            boolean processSucceeded = stoppedAfterScopedRepair || process.exitValue() == 0;
            boolean mcpFailed = hasFailedMcpToolCall(rawOutput);
            boolean success = processSucceeded && !mcpFailed;
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
            String summary = stoppedAfterScopedRepair
                    ? "Codex CLI stopped after dataset_apply_scoped_operations completed"
                    : summary(process.exitValue(), rawOutput, processSucceeded, mcpFailed);
            log.info("Codex CLI finished for session={} iteration={} success={} exitCode={} stoppedAfterScopedRepair={} elapsedMs={} summary={}",
                    request.sessionId(),
                    request.iterationNumber(),
                    success,
                    stoppedAfterScopedRepair ? "n/a" : process.exitValue(),
                    stoppedAfterScopedRepair,
                    elapsedMs,
                    summary);
            log.debug("Codex raw output tail for session={} iteration={}: {}",
                    request.sessionId(),
                    request.iterationNumber(),
                    tail(rawOutput, 6000));
            return new AgentResponse(success, summary, rawOutput);
        } catch (IOException ex) {
            log.warn("Could not start Codex CLI for session={} iteration={}: {}",
                    request.sessionId(), request.iterationNumber(), ex.getMessage(), ex);
            return new AgentResponse(false, "Could not start Codex CLI: " + ex.getMessage(), "");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Codex CLI execution was interrupted for session={} iteration={}",
                    request.sessionId(), request.iterationNumber(), ex);
            return new AgentResponse(false, "Codex CLI execution was interrupted", "");
        }
    }

    private boolean waitForProcessOrCompletedScopedRepair(Process process, ProcessOutput output, long startedAt)
            throws InterruptedException {
        long timeoutMillis = properties.getAgentTimeout().toMillis();
        long postApplyGraceMillis = properties.getAgentPostApplyGracePeriod().toMillis();
        while (process.isAlive()) {
            long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
            if (elapsedMillis >= timeoutMillis) {
                return false;
            }
            long scopedRepairCompletedAt = output.scopedRepairCompletedAt();
            if (scopedRepairCompletedAt > 0
                    && System.currentTimeMillis() - scopedRepairCompletedAt >= postApplyGraceMillis) {
                return true;
            }
            process.waitFor(WAIT_POLL_MILLIS, TimeUnit.MILLISECONDS);
        }
        return true;
    }

    private void readOutput(InputStream inputStream, ProcessOutput output) {
        try {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = inputStream.read(buffer)) != -1) {
                output.append(new String(buffer, 0, read, StandardCharsets.UTF_8));
            }
        } catch (IOException ex) {
            output.append("Could not read Codex CLI output: " + ex.getMessage());
        }
    }

    private String failureSummary(int exitCode, String rawOutput) {
        String extracted = extractMessage(rawOutput);
        if (!extracted.isBlank()) {
            return "Codex CLI failed with exit code " + exitCode + ": " + extracted;
        }
        return "Codex CLI failed with exit code " + exitCode + ". Output tail: " + tail(rawOutput, 700);
    }

    private String summary(int exitCode, String rawOutput, boolean processSucceeded, boolean mcpFailed) {
        if (!processSucceeded) {
            return failureSummary(exitCode, rawOutput);
        }
        if (mcpFailed) {
            String extracted = extractMessage(rawOutput);
            if (rawOutput.contains("user cancelled MCP tool call")) {
                return "Codex CLI completed, but MCP tool calls were blocked by approval/sandbox policy: "
                        + (extracted.isBlank() ? "user cancelled MCP tool call" : extracted);
            }
            if (!extracted.isBlank()) {
                return "Codex CLI completed, but MCP tool calls failed: " + extracted;
            }
            return "Codex CLI completed, but at least one MCP tool call failed. Output tail: "
                    + tail(rawOutput, 700);
        }
        return "Codex CLI completed";
    }

    private boolean hasFailedMcpToolCall(String rawOutput) {
        if (rawOutput == null || rawOutput.isBlank()) {
            return false;
        }
        return rawOutput.contains("\"type\":\"mcp_tool_call\"")
                && (rawOutput.contains("\"status\":\"failed\"")
                || rawOutput.contains("user cancelled MCP tool call"));
    }

    List<String> buildCommand() {
        List<String> command = new ArrayList<>();
        command.add(properties.getCodexCommand());
        command.add("exec");
        command.add("--json");
        if (properties.isCodexBypassApprovalsAndSandbox()) {
            command.add("--dangerously-bypass-approvals-and-sandbox");
        } else {
            command.add("--sandbox");
            command.add("read-only");
        }
        command.add("--skip-git-repo-check");
        if (properties.getCodexModel() != null && !properties.getCodexModel().isBlank()) {
            command.add("-m");
            command.add(properties.getCodexModel());
        }
        command.add("-C");
        command.add(properties.getWorkingDirectory());
        command.add("-");
        return command;
    }

    private String extractMessage(String rawOutput) {
        if (rawOutput == null || rawOutput.isBlank()) {
            return "";
        }
        Matcher matcher = JSON_ERROR_MESSAGE.matcher(rawOutput);
        String last = "";
        while (matcher.find()) {
            last = matcher.group(1)
                    .replace("\\\"", "\"")
                    .replace("\\n", " ")
                    .replace("\\\\", "\\");
        }
        return last;
    }

    private String tail(String value, int maxCharacters) {
        if (value == null || value.length() <= maxCharacters) {
            return value == null ? "" : value;
        }
        return value.substring(value.length() - maxCharacters);
    }

    private String printableCommand(List<String> command) {
        return command.stream()
                .map(part -> part.equals("-") ? "<stdin>" : part)
                .toList()
                .toString();
    }

    static final class ProcessOutput {
        private static final String SCOPED_REPAIR_TOOL = "dataset_apply_scoped_operations";
        private static final String MCP_TOOL_CALL = "\"type\":\"mcp_tool_call\"";
        private static final String COMPLETED = "\"status\":\"completed\"";

        private final StringBuilder value = new StringBuilder();
        private final int maxCharacters;
        private final AtomicLong scopedRepairCompletedAt = new AtomicLong();

        ProcessOutput(int maxCharacters) {
            this.maxCharacters = Math.max(maxCharacters, 10_000);
        }

        synchronized void append(String chunk) {
            value.append(chunk);
            if (value.length() > maxCharacters) {
                value.delete(0, value.length() - maxCharacters);
            }
            if (scopedRepairCompletedAt.get() == 0
                    && value.indexOf(SCOPED_REPAIR_TOOL) >= 0
                    && value.indexOf(MCP_TOOL_CALL) >= 0
                    && value.indexOf(COMPLETED) >= 0) {
                scopedRepairCompletedAt.compareAndSet(0, System.currentTimeMillis());
            }
        }

        synchronized String value() {
            return value.toString();
        }

        long scopedRepairCompletedAt() {
            return scopedRepairCompletedAt.get();
        }
    }
}
