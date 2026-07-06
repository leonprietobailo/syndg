package com.leonprieto.unir.tfe.healing.orchestrator.agent;

import com.leonprieto.unir.tfe.healing.orchestrator.api.RepairOperation;
import com.leonprieto.unir.tfe.healing.orchestrator.api.ScopedRepairOperationBatch;
import com.leonprieto.unir.tfe.healing.orchestrator.api.ScopedRepairResult;
import com.leonprieto.unir.tfe.healing.orchestrator.client.DatasetClient;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationWorkItem;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "healing.agent", havingValue = "fake")
public class FakeAgentClient implements AgentClient {

    private static final Pattern EXPECTED_TOTAL = Pattern.compile("Set total to ([0-9]+(?:\\.[0-9]+)?)");

    private final DatasetClient datasetClient;

    public FakeAgentClient(DatasetClient datasetClient) {
        this.datasetClient = datasetClient;
    }

    @Override
    public AgentResponse execute(AgentRequest request) {
        java.util.Optional<RepairOperation> operation = repairFor(request.workItem());
        if (operation.isEmpty()) {
            return new AgentResponse(false, "Fake agent found no supported repairs", "");
        }
        ScopedRepairResult result = datasetClient.applyScopedOperations(
                new ScopedRepairOperationBatch(
                        request.sessionId(),
                        request.iterationNumber(),
                        request.workItem().target(),
                        List.of(operation.get())));
        return new AgentResponse(result.accepted(), result.status(), String.valueOf(result));
    }

    private java.util.Optional<RepairOperation> repairFor(ValidationWorkItem workItem) {
        String ruleId = workItem.target().ruleId();
        Long entityId = entityId(workItem);
        return switch (ruleId) {
            case "CUSTOMER_EMAIL_REQUIRED", "CUSTOMER_EMAIL_FORMAT" -> update(workItem, "Customer", entityId,
                    Map.of("email", "fixed-" + entityId + "@example.com"));
            case "PRODUCT_SKU_REQUIRED", "PRODUCT_SKU_UNIQUE" -> update(workItem, "Product", entityId,
                    Map.of("sku", "SKU-FIXED-" + entityId));
            case "PRODUCT_PRICE_POSITIVE" -> update(workItem, "Product", entityId,
                    Map.of("price", "1.00"));
            case "ORDER_DATE_NOT_FUTURE" -> update(workItem, "Order", entityId,
                    Map.of("orderDate", LocalDate.now().toString()));
            case "ORDER_LINE_QUANTITY_POSITIVE" -> update(workItem, "OrderLine", entityId,
                    Map.of("quantity", 1));
            case "ORDER_TOTAL_MATCHES_LINES" -> update(workItem, "Order", entityId,
                    Map.of("total", expectedTotal(workItem).toPlainString()));
            default -> java.util.Optional.empty();
        };
    }

    private java.util.Optional<RepairOperation> update(
            ValidationWorkItem workItem,
            String entityType,
            Long entityId,
            Map<String, Object> changes) {
        Map<String, Object> record = datasetClient.getRecord(entityType, entityId);
        Long version = ((Number) record.get("version")).longValue();
        return java.util.Optional.of(new RepairOperation(
                "UPDATE_FIELD",
                entityType,
                entityId,
                version,
                changes,
                "Fix " + workItem.target().ruleId() + ": " + workItem.message(),
                workItem.sampleViolationIds()));
    }

    private Long entityId(ValidationWorkItem workItem) {
        if (workItem.target().validationKind() == ValidationKind.LIST) {
            return Long.valueOf(workItem.sampleEntityIds().getFirst());
        }
        return Long.valueOf(workItem.target().entityId());
    }

    private BigDecimal expectedTotal(ValidationWorkItem workItem) {
        Matcher matcher = EXPECTED_TOTAL.matcher(workItem.repairHint());
        if (matcher.find()) {
            return new BigDecimal(matcher.group(1));
        }
        throw new IllegalArgumentException("Could not infer expected total from repair hint: " + workItem.repairHint());
    }
}
