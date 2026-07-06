package com.leonprieto.unir.tfe.dataset.service.validation;

import com.leonprieto.unir.tfe.dataset.model.domain.OrderLine;
import com.leonprieto.unir.tfe.dataset.model.domain.Product;
import com.leonprieto.unir.tfe.dataset.model.metadata.EntityMetadataService;
import com.leonprieto.unir.tfe.dataset.model.repository.OrderLineRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.ProductRepository;
import com.leonprieto.unir.tfe.dataset.model.validation.DatasetValidationRules;
import com.leonprieto.unir.tfe.dataset.model.validation.DatasetValidator;
import com.leonprieto.unir.tfe.dataset.service.api.ListValidationIssueContext;
import com.leonprieto.unir.tfe.dataset.service.repair.DatasetRecordService;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationRepairPhase;
import com.leonprieto.unir.tfe.validation.core.ValidationRepairPlan;
import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import com.leonprieto.unir.tfe.validation.core.ValidationTarget;
import com.leonprieto.unir.tfe.validation.core.ValidationViolation;
import com.leonprieto.unir.tfe.validation.core.ValidationWorkItem;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class ValidationFacade {

    private static final int WORK_ITEM_SAMPLE_LIMIT = 10;
    private static final int LIST_CONTEXT_DEFAULT_LIMIT = 20;
    private static final int LIST_CONTEXT_MAX_LIMIT = 50;

    private final DatasetValidator datasetValidator;
    private final EntityMetadataService metadataService;
    private final DatasetRecordService recordService;
    private final ProductRepository productRepository;
    private final OrderLineRepository orderLineRepository;
    private final AtomicReference<ValidationReport> lastReport = new AtomicReference<>();

    public ValidationFacade(
            DatasetValidator datasetValidator,
            EntityMetadataService metadataService,
            DatasetRecordService recordService,
            ProductRepository productRepository,
            OrderLineRepository orderLineRepository) {
        this.datasetValidator = datasetValidator;
        this.metadataService = metadataService;
        this.recordService = recordService;
        this.productRepository = productRepository;
        this.orderLineRepository = orderLineRepository;
    }

    public ValidationReport runAll() {
        ValidationReport report = datasetValidator.validateAll();
        lastReport.set(report);
        return report;
    }

    public ValidationReport runScoped(String entityType, ValidationKind validationKind) {
        return datasetValidator.validate(metadataService.normalize(entityType), validationKind);
    }

    public ValidationReport lastReport() {
        ValidationReport report = lastReport.get();
        return report == null ? runAll() : report;
    }

    public ValidationRepairPlan repairPlan() {
        return new ValidationRepairPlan(List.of(
                phase("Customer", List.of()),
                phase("Product", List.of()),
                phase("Order", List.of("Customer")),
                phase("OrderLine", List.of("Order", "Product"))));
    }

    public ValidationSummary summary() {
        return summary(runAll());
    }

    public ValidationSummary summary(ValidationReport report) {
        ValidationReport effectiveReport = report == null ? ValidationReport.empty() : report;
        Map<String, Long> totalsByEntityType = effectiveReport.violations().stream()
                .collect(Collectors.groupingBy(
                        ValidationViolation::entityType,
                        LinkedHashMap::new,
                        Collectors.counting()));
        Map<ValidationKind, Long> totalsByValidationKind = new EnumMap<>(ValidationKind.class);
        effectiveReport.violations().forEach(violation -> totalsByValidationKind.merge(kindFor(violation), 1L, Long::sum));
        return new ValidationSummary(
                effectiveReport.generatedAt(),
                effectiveReport.valid(),
                effectiveReport.totalViolations(),
                effectiveReport.blockingViolations(),
                effectiveReport.fingerprint(),
                effectiveReport.totalsBySeverity(),
                totalsByEntityType,
                totalsByValidationKind);
    }

    public ValidationWorkItem nextIssue(String entityType, ValidationKind validationKind) {
        String normalizedEntityType = metadataService.normalize(entityType);
        ValidationKind effectiveKind = validationKind == null ? ValidationKind.ENTITY : validationKind;
        ValidationReport report = runScoped(normalizedEntityType, effectiveKind);
        if (report.violations().isEmpty()) {
            return null;
        }
        return effectiveKind == ValidationKind.LIST
                ? listWorkItem(normalizedEntityType, report)
                : entityWorkItem(normalizedEntityType, report);
    }

    public ListValidationIssueContext listIssueContext(
            String entityType,
            String ruleId,
            String groupKey,
            Integer offset,
            Integer limit) {
        String normalizedEntityType = metadataService.normalize(entityType);
        int effectiveOffset = offset == null || offset < 0 ? 0 : offset;
        int effectiveLimit = limit == null || limit <= 0
                ? LIST_CONTEXT_DEFAULT_LIMIT
                : Math.min(limit, LIST_CONTEXT_MAX_LIMIT);
        String normalizedGroupKey = normalizeGroupKey(groupKey);
        List<Map<String, Object>> matches = listContextRecords(normalizedEntityType, ruleId, normalizedGroupKey);
        List<Map<String, Object>> page = matches.stream()
                .skip(effectiveOffset)
                .limit(effectiveLimit)
                .toList();
        return new ListValidationIssueContext(
                new ValidationTarget(normalizedEntityType, ValidationKind.LIST, ruleId, "", normalizedGroupKey),
                effectiveOffset,
                effectiveLimit,
                matches.size(),
                effectiveOffset + page.size() < matches.size(),
                page);
    }

    private List<Map<String, Object>> listContextRecords(String entityType, String ruleId, String groupKey) {
        if ("Product".equals(entityType) && "PRODUCT_SKU_UNIQUE".equals(ruleId)) {
            return productRepository.findAll().stream()
                    .filter(product -> normalizeGroupKey(product.getSku()).equals(groupKey))
                    .sorted(Comparator.comparing(Product::getId))
                    .map(recordService::toMap)
                    .toList();
        }
        if ("OrderLine".equals(entityType) && "ORDER_LINE_SEQUENCE_CONTIGUOUS".equals(ruleId)) {
            Long orderId = orderIdFromGroupKey(groupKey);
            return orderLineRepository.findAll().stream()
                    .filter(line -> line.getOrder() != null && Objects.equals(line.getOrder().getId(), orderId))
                    .sorted(Comparator
                            .comparingInt(OrderLine::getLineNumber)
                            .thenComparing(OrderLine::getId))
                    .map(recordService::toMap)
                    .toList();
        }
        return List.of();
    }

    private ValidationRepairPhase phase(String entityType, List<String> parents) {
        return new ValidationRepairPhase(entityType, parents, List.of(ValidationKind.ENTITY, ValidationKind.LIST));
    }

    private ValidationWorkItem entityWorkItem(String entityType, ValidationReport report) {
        ValidationViolation violation = report.sortedViolations().getFirst();
        ValidationTarget target = new ValidationTarget(
                entityType,
                ValidationKind.ENTITY,
                violation.ruleId(),
                violation.entityId(),
                "");
        return new ValidationWorkItem(
                violation.violationId(),
                target,
                violation.severity(),
                violation.fieldPath(),
                violation.currentValue(),
                violation.message(),
                violation.repairHint(),
                1,
                List.of(violation.entityId()),
                List.of(violation.violationId()),
                false);
    }

    private ValidationWorkItem listWorkItem(String entityType, ValidationReport report) {
        Map<String, List<ValidationViolation>> groups = report.violations().stream()
                .collect(Collectors.groupingBy(
                        this::groupKey,
                        LinkedHashMap::new,
                        Collectors.toList()));
        List<ValidationViolation> group = groups.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .findFirst()
                .map(Map.Entry::getValue)
                .orElse(List.of());
        ValidationViolation first = group.stream()
                .sorted(Comparator
                        .comparing(ValidationViolation::entityType)
                        .thenComparing(ValidationViolation::entityId)
                        .thenComparing(ValidationViolation::ruleId)
                        .thenComparing(ValidationViolation::fieldPath))
                .findFirst()
                .orElseThrow();
        String groupKey = groupKey(first);
        List<String> sampleEntityIds = group.stream()
                .map(ValidationViolation::entityId)
                .distinct()
                .sorted()
                .limit(WORK_ITEM_SAMPLE_LIMIT)
                .toList();
        List<String> sampleViolationIds = group.stream()
                .map(ValidationViolation::violationId)
                .distinct()
                .sorted()
                .limit(WORK_ITEM_SAMPLE_LIMIT)
                .toList();
        ValidationTarget target = new ValidationTarget(entityType, ValidationKind.LIST, first.ruleId(), "", groupKey);
        return new ValidationWorkItem(
                entityType + ":" + ValidationKind.LIST + ":" + first.ruleId() + ":" + groupKey,
                target,
                first.severity(),
                first.fieldPath(),
                first.currentValue(),
                "List validation " + first.ruleId() + " failed for " + group.size() + " " + entityType + " records.",
                first.repairHint(),
                group.size(),
                sampleEntityIds,
                sampleViolationIds,
                group.size() > WORK_ITEM_SAMPLE_LIMIT);
    }

    private ValidationKind kindFor(ValidationViolation violation) {
        if (isListRule(violation.entityType(), violation.ruleId())) {
            return ValidationKind.LIST;
        }
        return ValidationKind.ENTITY;
    }

    private String groupKey(ValidationViolation violation) {
        if ("PRODUCT_SKU_UNIQUE".equals(violation.ruleId())) {
            return normalizeGroupKey(violation.currentValue());
        }
        if ("ORDER_LINE_SEQUENCE_CONTIGUOUS".equals(violation.ruleId())) {
            return orderGroupKey(violation.currentValue());
        }
        return normalizeGroupKey(String.join(":", violation.ruleId(), violation.fieldPath(), violation.currentValue()));
    }

    private boolean isListRule(String entityType, String ruleId) {
        return DatasetValidationRules.catalog().stream()
                .anyMatch(definition -> definition.entityType().equals(entityType)
                        && definition.ruleId().equals(ruleId)
                        && definition.validationKind() == ValidationKind.LIST);
    }

    private String orderGroupKey(String currentValue) {
        String normalized = Objects.toString(currentValue, "");
        for (String part : normalized.split(",")) {
            String[] keyValue = part.split("=", 2);
            if (keyValue.length == 2 && "orderId".equals(keyValue[0].trim())) {
                return normalizeGroupKey("order:" + keyValue[1].trim());
            }
        }
        return normalizeGroupKey(normalized);
    }

    private Long orderIdFromGroupKey(String groupKey) {
        String normalized = normalizeGroupKey(groupKey);
        if (!normalized.startsWith("ORDER:")) {
            throw new IllegalArgumentException("Invalid order line sequence group key: " + groupKey);
        }
        return Long.valueOf(normalized.substring("ORDER:".length()));
    }

    private String normalizeGroupKey(String value) {
        return Objects.toString(value, "").trim().toUpperCase(Locale.ROOT);
    }
}
