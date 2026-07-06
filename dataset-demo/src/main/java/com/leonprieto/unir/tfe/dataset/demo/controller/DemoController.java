package com.leonprieto.unir.tfe.dataset.demo.controller;

import com.leonprieto.unir.tfe.dataset.demo.api.DemoRepairLogDto;
import com.leonprieto.unir.tfe.dataset.demo.catalog.DemoDatabaseCatalog;
import com.leonprieto.unir.tfe.dataset.demo.catalog.DemoDatabaseOption;
import com.leonprieto.unir.tfe.dataset.demo.database.DemoDatabaseExecutor;
import com.leonprieto.unir.tfe.dataset.demo.repair.ReadonlyRepairLogService;
import com.leonprieto.unir.tfe.dataset.demo.service.ReadonlyDatasetRecordService;
import com.leonprieto.unir.tfe.dataset.demo.validation.ReadonlyValidationService;
import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/demo")
public class DemoController {

    private final DemoDatabaseCatalog catalog;
    private final DemoDatabaseExecutor executor;
    private final ReadonlyDatasetRecordService recordService;
    private final ReadonlyValidationService validationService;
    private final ReadonlyRepairLogService repairLogService;

    public DemoController(
            DemoDatabaseCatalog catalog,
            DemoDatabaseExecutor executor,
            ReadonlyDatasetRecordService recordService,
            ReadonlyValidationService validationService,
            ReadonlyRepairLogService repairLogService) {
        this.catalog = catalog;
        this.executor = executor;
        this.recordService = recordService;
        this.validationService = validationService;
        this.repairLogService = repairLogService;
    }

    @GetMapping("/databases")
    public List<DemoDatabaseOption> databases() {
        return catalog.options();
    }

    @GetMapping("/dataset/metadata")
    public List<Map<String, Object>> metadata(@RequestParam(required = false) String db) {
        return executor.call(db, recordService::metadata);
    }

    @GetMapping("/dataset/{entityType}")
    public List<Map<String, Object>> records(
            @PathVariable String entityType,
            @RequestParam(required = false) String db,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Integer limit) {
        return executor.call(db, () -> recordService.findRecords(entityType, query, limit));
    }

    @GetMapping("/validation/summary")
    public ValidationSummary summary(@RequestParam(required = false) String db) {
        return executor.call(db, validationService::summary);
    }

    @GetMapping("/validation/report")
    public ValidationReport report(@RequestParam(required = false) String db) {
        return executor.call(db, validationService::report);
    }

    @GetMapping("/repairs/latest/log")
    public DemoRepairLogDto latestRepairLog(@RequestParam(required = false) String db) {
        return executor.call(db, repairLogService::latestLog);
    }
}
