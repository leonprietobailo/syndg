package com.leonprieto.unir.tfe.healing.orchestrator.prompt;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationRepairPhase;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import com.leonprieto.unir.tfe.validation.core.ValidationWorkItem;
import org.springframework.stereotype.Component;

@Component
public class HealingPromptFactory {

    private final ObjectMapper objectMapper;

    public HealingPromptFactory(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String buildPrompt(
            String sessionId,
            int iterationNumber,
            ValidationRepairPhase phase,
            ValidationWorkItem workItem,
            ValidationSummary summary) {
        boolean listValidation = workItem.target().validationKind() == ValidationKind.LIST;
        boolean parentReferenceValidation = !listValidation
                && ("customerId".equals(workItem.fieldPath()) || "productId".equals(workItem.fieldPath()));
        boolean orderLineAmountValidation = !listValidation
                && "OrderLine".equals(workItem.target().entityType())
                && ("quantity".equals(workItem.fieldPath()) || "unitPrice".equals(workItem.fieldPath()));
        return """
                You are repairing a local demo dataset through scoped MCP tools.

                Hard constraints:
                - Do not modify files or use shell commands to change data.
                - Use only the dataset MCP tools exposed by dataset-service.
                - First inspect any record you intend to change with dataset_get_record or dataset_get_records_by_ids to obtain its current version.
                - Apply changes only through dataset_apply_scoped_operations.
                - Every UPDATE_FIELD operation must include expectedVersion from the latest record.
                - Prefer the smallest data change that satisfies the validation message and repair hint.
                - Repair only the current validation work item.
                - If repairing an OrderLine amount field changes the parent Order total validation, do not repair the Order in this scoped operation; a later Order work item will handle total.
                - Do not call MCP tools in parallel; wait for each tool result before deciding the next call.
                - Do not call validation_run_all or validation_get_report; those are debug-only full-report tools.
                - Do not call repair_get_session_log during normal repair; the session log can be large and is for external diagnostics.
                - After dataset_apply_scoped_operations returns, do not call any more tools; return the final summary immediately.

                Repair session:
                - sessionId: %s
                - iterationNumber: %d
                - entityType: %s
                - validationKind: %s
                - parentEntityTypes: %s

                Entity model:
                - Customer: id, version, name, email. Mutable fields: name, email.
                - Product: id, version, name, sku, price. Mutable fields: name, sku, price.
                - Order: id, version, customerId, orderDate, total, lineCount. Mutable fields: customerId, orderDate, total.
                - OrderLine: id, version, orderId, productId, lineNumber, quantity, unitPrice. Mutable fields: productId, lineNumber, quantity, unitPrice.

                Scoped MCP tools for this task:
                - validation_get_summary
                - validation_next_issue
                - validation_get_list_issue_context
                - dataset_get_record
                - dataset_find_records
                - dataset_get_records_by_ids
                - dataset_apply_scoped_operations

                Compact validation summary JSON:
                %s

                Current validation work item JSON:
                %s

                Complete one scoped repair now:
                1. Repair exactly this work item; do not choose a different validation issue.
                2. %s
                3. Call dataset_apply_scoped_operations once. The batch target must exactly match the work item target.
                4. %s
                5. %s
                """.formatted(
                sessionId,
                iterationNumber,
                phase.entityType(),
                workItem.target().validationKind(),
                phase.parentEntityTypes(),
                json(summary),
                json(workItem),
                listValidation
                        ? "Use validation_get_list_issue_context only if the sample ids are insufficient, and page the group instead of requesting all data."
                        : parentReferenceValidation
                                ? "Inspect the target record, then use dataset_find_records with limit 1 on the required parent entity to choose an existing id."
                                : "Inspect only the single record needed for the repair.",
                listValidation
                        ? "Use the smallest operation batch needed to improve this group."
                        : "Use an operations array containing exactly one operation.",
                orderLineAmountValidation
                        ? "Return a short summary naming the target, field(s), sample violation id(s), and any expected follow-up parent Order total validation."
                        : "Return a short summary naming the target, field(s), and sample violation id(s) repaired.");
    }

    public String summarizePrompt(String prompt) {
        return prompt.length() <= 4000 ? prompt : prompt.substring(0, 4000);
    }

    private String json(Object value) {
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize prompt payload", ex);
        }
    }
}
