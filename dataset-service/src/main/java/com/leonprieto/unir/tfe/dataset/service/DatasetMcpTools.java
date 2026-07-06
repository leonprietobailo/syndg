package com.leonprieto.unir.tfe.dataset.service;

import com.leonprieto.unir.tfe.dataset.service.api.RepairLogDto;
import com.leonprieto.unir.tfe.dataset.service.api.RepairOperationBatch;
import com.leonprieto.unir.tfe.dataset.service.api.RepairResult;
import com.leonprieto.unir.tfe.dataset.service.api.ListValidationIssueContext;
import com.leonprieto.unir.tfe.dataset.service.api.ScopedRepairOperationBatch;
import com.leonprieto.unir.tfe.dataset.service.api.ScopedRepairResult;
import com.leonprieto.unir.tfe.dataset.service.repair.DatasetRecordService;
import com.leonprieto.unir.tfe.dataset.service.repair.DatasetRepairService;
import com.leonprieto.unir.tfe.dataset.service.repair.RepairAuditService;
import com.leonprieto.unir.tfe.dataset.service.validation.ValidationFacade;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationRepairPlan;
import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import com.leonprieto.unir.tfe.validation.core.ValidationWorkItem;
import java.util.List;
import java.util.Map;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class DatasetMcpTools {

    private final ValidationFacade validationFacade;
    private final DatasetRecordService recordService;
    private final DatasetRepairService repairService;
    private final RepairAuditService auditService;

    public DatasetMcpTools(
            ValidationFacade validationFacade,
            DatasetRecordService recordService,
            DatasetRepairService repairService,
            RepairAuditService auditService) {
        this.validationFacade = validationFacade;
        this.recordService = recordService;
        this.repairService = repairService;
        this.auditService = auditService;
    }

    @Tool(name = "validation_run_all", description = "Debug-only: run every static validation rule over the whole dataset and return the full validation report.")
    public ValidationReport validationRunAll() {
        return validationFacade.runAll();
    }

    @Tool(name = "validation_get_report", description = "Debug-only: return the latest full validation report, running validation first if no report exists.")
    public ValidationReport validationGetReport() {
        return validationFacade.lastReport();
    }

    @Tool(name = "validation_get_repair_plan", description = "Return ordered table phases for scoped healing, including parent metadata and validation kinds.")
    public ValidationRepairPlan validationGetRepairPlan() {
        return validationFacade.repairPlan();
    }

    @Tool(name = "validation_get_summary", description = "Run validation and return compact totals only; never returns raw violation lists.")
    public ValidationSummary validationGetSummary() {
        return validationFacade.summary();
    }

    @Tool(name = "validation_next_issue", description = "Return the next focused validation work item for one entity type and validation kind, or null when that phase is clean.")
    public ValidationWorkItem validationNextIssue(
            @ToolParam(required = true, description = "Entity type: Customer, Product, Order, or OrderLine.") String entityType,
            @ToolParam(required = true, description = "Validation kind: ENTITY or LIST.") ValidationKind validationKind) {
        return validationFacade.nextIssue(entityType, validationKind);
    }

    @Tool(name = "validation_get_list_issue_context", description = "Page focused records for one list validation group. Results are capped server-side.")
    public ListValidationIssueContext validationGetListIssueContext(
            @ToolParam(required = true, description = "Entity type for the list validation group.") String entityType,
            @ToolParam(required = true, description = "Rule id for the list validation group.") String ruleId,
            @ToolParam(required = true, description = "Stable group key returned by validation_next_issue.") String groupKey,
            @ToolParam(required = false, description = "Zero-based offset for the page.") Integer offset,
            @ToolParam(required = false, description = "Maximum records to return; capped server-side.") Integer limit) {
        return validationFacade.listIssueContext(entityType, ruleId, groupKey, offset, limit);
    }

    @Tool(name = "dataset_get_record", description = "Fetch one dataset record by entity type and id. Use this before updating to obtain the current version.")
    public Map<String, Object> datasetGetRecord(
            @ToolParam(required = true, description = "Entity type: Customer, Product, Order, or OrderLine.") String entityType,
            @ToolParam(required = true, description = "Numeric record id.") Long entityId) {
        return recordService.getRecord(entityType, entityId);
    }

    @Tool(name = "dataset_find_records", description = "Search dataset records by entity type with an optional text query and limit.")
    public List<Map<String, Object>> datasetFindRecords(
            @ToolParam(required = true, description = "Entity type: Customer, Product, Order, or OrderLine.") String entityType,
            @ToolParam(required = false, description = "Optional text query matched against the record JSON.") String query,
            @ToolParam(required = false, description = "Maximum number of records to return, capped at 100.") Integer limit) {
        return recordService.findRecords(entityType, query, limit);
    }

    @Tool(name = "dataset_get_records_by_ids", description = "Fetch a bounded set of selected records by entity type and ids.")
    public List<Map<String, Object>> datasetGetRecordsByIds(
            @ToolParam(required = true, description = "Entity type: Customer, Product, Order, or OrderLine.") String entityType,
            @ToolParam(required = true, description = "Numeric record ids to fetch; capped at 100.") List<Long> ids) {
        return recordService.getRecordsByIds(entityType, ids);
    }

    @Tool(name = "dataset_preview_operations", description = "Legacy/debug: validate a proposed unscoped repair batch against policy without modifying data.")
    public RepairResult datasetPreviewOperations(
            @ToolParam(required = true, description = "Repair batch with sessionId, iterationNumber, and operations.") RepairOperationBatch batch) {
        return repairService.previewOperations(batch);
    }

    @Tool(name = "dataset_apply_operations", description = "Legacy/debug: apply an unscoped repair batch and return full reports. Prefer dataset_apply_scoped_operations for healing.")
    public RepairResult datasetApplyOperations(
            @ToolParam(required = true, description = "Repair batch with sessionId, iterationNumber, and operations.") RepairOperationBatch batch) {
        return repairService.applyOperations(batch);
    }

    @Tool(name = "dataset_apply_scoped_operations", description = "Apply a policy-checked repair batch for one validation target and return compact before/after summaries.")
    public ScopedRepairResult datasetApplyScopedOperations(
            @ToolParam(required = true, description = "Scoped repair batch with sessionId, iterationNumber, target, and operations.") ScopedRepairOperationBatch batch) {
        return repairService.applyScopedOperations(batch);
    }

    @Tool(name = "repair_get_session_log", description = "Return audit information for a repair session.")
    public RepairLogDto repairGetSessionLog(
            @ToolParam(required = true, description = "Repair session id.") String sessionId) {
        return auditService.getLog(sessionId);
    }
}
