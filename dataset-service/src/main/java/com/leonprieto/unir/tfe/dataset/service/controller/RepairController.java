package com.leonprieto.unir.tfe.dataset.service.controller;

import com.leonprieto.unir.tfe.dataset.service.api.CompleteRepairSessionRequest;
import com.leonprieto.unir.tfe.dataset.service.api.CreateRepairSessionRequest;
import com.leonprieto.unir.tfe.dataset.service.api.IterationAuditRequest;
import com.leonprieto.unir.tfe.dataset.service.api.RepairLogDto;
import com.leonprieto.unir.tfe.dataset.service.api.RepairOperationBatch;
import com.leonprieto.unir.tfe.dataset.service.api.RepairResult;
import com.leonprieto.unir.tfe.dataset.service.api.RepairSessionDto;
import com.leonprieto.unir.tfe.dataset.service.api.ScopedRepairOperationBatch;
import com.leonprieto.unir.tfe.dataset.service.api.ScopedRepairResult;
import com.leonprieto.unir.tfe.dataset.service.repair.DatasetRepairService;
import com.leonprieto.unir.tfe.dataset.service.repair.RepairAuditService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/repairs")
public class RepairController {

    private final DatasetRepairService repairService;
    private final RepairAuditService auditService;

    public RepairController(DatasetRepairService repairService, RepairAuditService auditService) {
        this.repairService = repairService;
        this.auditService = auditService;
    }

    @PostMapping("/sessions")
    public RepairSessionDto createSession(@RequestBody(required = false) CreateRepairSessionRequest request) {
        return repairService.createSession(request == null ? null : request.notes());
    }

    @PostMapping("/sessions/{sessionId}/complete")
    public RepairSessionDto completeSession(
            @PathVariable String sessionId,
            @RequestBody CompleteRepairSessionRequest request) {
        return repairService.completeSession(sessionId, request);
    }

    @GetMapping("/sessions/{sessionId}/log")
    public RepairLogDto log(@PathVariable String sessionId) {
        return auditService.getLog(sessionId);
    }

    @PostMapping("/iterations")
    public void recordIteration(@RequestBody IterationAuditRequest request) {
        auditService.recordIteration(request);
    }

    @PostMapping("/operations/preview")
    public RepairResult preview(@RequestBody RepairOperationBatch request) {
        return repairService.previewOperations(request);
    }

    @PostMapping("/operations/apply")
    public RepairResult apply(@RequestBody RepairOperationBatch request) {
        return repairService.applyOperations(request);
    }

    @PostMapping("/operations/apply-scoped")
    public ScopedRepairResult applyScoped(@RequestBody ScopedRepairOperationBatch request) {
        return repairService.applyScopedOperations(request);
    }
}
