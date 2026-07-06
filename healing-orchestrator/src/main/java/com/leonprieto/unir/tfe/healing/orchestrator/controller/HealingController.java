package com.leonprieto.unir.tfe.healing.orchestrator.controller;

import com.leonprieto.unir.tfe.healing.orchestrator.api.HealingRunRequest;
import com.leonprieto.unir.tfe.healing.orchestrator.api.HealingRunResult;
import com.leonprieto.unir.tfe.healing.orchestrator.api.HealingRunStatusDto;
import com.leonprieto.unir.tfe.healing.orchestrator.service.HealingRunManager;
import com.leonprieto.unir.tfe.healing.orchestrator.service.HealingOrchestratorService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/healing")
public class HealingController {

    private final HealingOrchestratorService orchestratorService;
    private final HealingRunManager runManager;

    public HealingController(HealingOrchestratorService orchestratorService, HealingRunManager runManager) {
        this.orchestratorService = orchestratorService;
        this.runManager = runManager;
    }

    @PostMapping("/run")
    public HealingRunResult run(@RequestBody(required = false) HealingRunRequest request) {
        return orchestratorService.run(request == null ? null : request.notes());
    }

    @PostMapping("/runs")
    public ResponseEntity<HealingRunStatusDto> start(@RequestBody(required = false) HealingRunRequest request) {
        return ResponseEntity.accepted().body(runManager.start(request));
    }

    @GetMapping("/runs/current")
    public ResponseEntity<HealingRunStatusDto> current() {
        HealingRunStatusDto status = runManager.current();
        return status == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(status);
    }

    @GetMapping("/runs/{runId}")
    public HealingRunStatusDto get(@PathVariable String runId) {
        return runManager.get(runId);
    }
}
