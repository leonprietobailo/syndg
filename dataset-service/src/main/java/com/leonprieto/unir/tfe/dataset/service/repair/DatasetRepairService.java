package com.leonprieto.unir.tfe.dataset.service.repair;

import com.leonprieto.unir.tfe.dataset.model.domain.Customer;
import com.leonprieto.unir.tfe.dataset.model.domain.CustomerOrder;
import com.leonprieto.unir.tfe.dataset.model.domain.OrderLine;
import com.leonprieto.unir.tfe.dataset.model.domain.Product;
import com.leonprieto.unir.tfe.dataset.model.metadata.EntityMetadataService;
import com.leonprieto.unir.tfe.dataset.model.repository.CustomerOrderRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.CustomerRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.OrderLineRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.ProductRepository;
import com.leonprieto.unir.tfe.dataset.service.api.CompleteRepairSessionRequest;
import com.leonprieto.unir.tfe.dataset.service.api.OperationResult;
import com.leonprieto.unir.tfe.dataset.service.api.RepairOperation;
import com.leonprieto.unir.tfe.dataset.service.api.RepairOperationBatch;
import com.leonprieto.unir.tfe.dataset.service.api.RepairResult;
import com.leonprieto.unir.tfe.dataset.service.api.RepairSessionDto;
import com.leonprieto.unir.tfe.dataset.service.api.ScopedRepairOperationBatch;
import com.leonprieto.unir.tfe.dataset.service.api.ScopedRepairResult;
import com.leonprieto.unir.tfe.dataset.service.validation.ValidationFacade;
import com.leonprieto.unir.tfe.validation.core.Severity;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import com.leonprieto.unir.tfe.validation.core.ValidationTarget;
import com.leonprieto.unir.tfe.validation.core.ValidationViolation;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class DatasetRepairService {

    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final CustomerOrderRepository orderRepository;
    private final OrderLineRepository orderLineRepository;
    private final EntityMetadataService metadataService;
    private final DatasetRecordService recordService;
    private final ValidationFacade validationFacade;
    private final RepairAuditService auditService;
    private final EntityManager entityManager;
    private final TransactionTemplate transactionTemplate;

    public DatasetRepairService(
            CustomerRepository customerRepository,
            ProductRepository productRepository,
            CustomerOrderRepository orderRepository,
            OrderLineRepository orderLineRepository,
            EntityMetadataService metadataService,
            DatasetRecordService recordService,
            ValidationFacade validationFacade,
            RepairAuditService auditService,
            EntityManager entityManager,
            PlatformTransactionManager transactionManager) {
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.orderLineRepository = orderLineRepository;
        this.metadataService = metadataService;
        this.recordService = recordService;
        this.validationFacade = validationFacade;
        this.auditService = auditService;
        this.entityManager = entityManager;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public RepairSessionDto createSession(String notes) {
        return auditService.createSession(validationFacade.runAll(), notes);
    }

    public RepairSessionDto completeSession(String sessionId, CompleteRepairSessionRequest request) {
        return auditService.completeSession(sessionId, request.status(), request.finalViolationCount());
    }

    public RepairResult previewOperations(RepairOperationBatch batch) {
        ValidationReport before = validationFacade.runAll();
        List<OperationResult> operationResults = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        for (RepairOperation operation : batch.operations()) {
            try {
                validatePolicy(operation);
                Map<String, Object> snapshot = operation.entityId() == null
                        ? Map.of()
                        : recordService.getRecord(operation.entityType(), operation.entityId());
                operationResults.add(new OperationResult(operation, "PREVIEW", snapshot, Map.of(), null));
            } catch (RuntimeException ex) {
                errors.add(ex.getMessage());
                operationResults.add(OperationResult.rejected(operation, ex.getMessage()));
            }
        }
        return new RepairResult(errors.isEmpty(), errors.isEmpty() ? "PREVIEW_ACCEPTED" : "PREVIEW_REJECTED",
                before, before, operationResults, errors);
    }

    public RepairResult applyOperations(RepairOperationBatch batch) {
        RepairOperationBatch normalizedBatch = normalizeBatch(batch);
        try {
            RepairResult result = transactionTemplate.execute(status -> applyInsideTransaction(normalizedBatch));
            auditService.recordOperationResults(normalizedBatch, result);
            return result;
        } catch (RepairRejectedException ex) {
            auditService.recordOperationResults(normalizedBatch, ex.result());
            return ex.result();
        }
    }

    public ScopedRepairResult applyScopedOperations(ScopedRepairOperationBatch batch) {
        if (batch == null) {
            throw new IllegalArgumentException("batch must not be null");
        }
        if (batch.target() == null) {
            throw new IllegalArgumentException("target must not be null");
        }
        validateScopedTarget(batch);
        RepairOperationBatch repairBatch = normalizeBatch(new RepairOperationBatch(
                batch.sessionId(),
                batch.iterationNumber(),
                batch.operations()));
        RepairResult result = applyOperations(repairBatch);
        return new ScopedRepairResult(
                result.accepted(),
                result.status(),
                batch.target(),
                validationFacade.summary(result.beforeReport()),
                validationFacade.summary(result.afterReport()),
                result.operations(),
                result.errors());
    }

    private void validateScopedTarget(ScopedRepairOperationBatch batch) {
        ValidationTarget target = batch.target();
        String targetEntityType = metadataService.normalize(target.entityType());
        if (target.validationKind() == ValidationKind.ENTITY && batch.operations().size() != 1) {
            throw new IllegalArgumentException("ENTITY scoped repairs require exactly one operation");
        }
        for (RepairOperation operation : batch.operations()) {
            String operationEntityType = metadataService.normalize(operation.entityType());
            if (!operationEntityType.equals(targetEntityType)) {
                throw new IllegalArgumentException("Operation entityType " + operationEntityType
                        + " does not match scoped target entityType " + targetEntityType);
            }
            if (target.validationKind() == ValidationKind.ENTITY
                    && !Objects.equals(operation.entityId(), Long.valueOf(target.entityId()))) {
                throw new IllegalArgumentException("Operation entityId " + operation.entityId()
                        + " does not match scoped target entityId " + target.entityId());
            }
        }
    }

    private RepairResult applyInsideTransaction(RepairOperationBatch batch) {
        ValidationReport before = validationFacade.runAll();
        List<OperationResult> operationResults = new ArrayList<>();

        for (RepairOperation operation : batch.operations()) {
            try {
                validatePolicy(operation);
                operationResults.add(applyOperation(operation));
            } catch (RuntimeException ex) {
                operationResults = rolledBack(operationResults, ex.getMessage());
                operationResults.add(OperationResult.rejected(operation, ex.getMessage()));
                throw new RepairRejectedException(new RepairResult(false, "ROLLED_BACK_POLICY_REJECTED",
                        before, before, operationResults, List.of(ex.getMessage())));
            }
        }

        entityManager.flush();
        ValidationReport after = validationFacade.runAll();
        List<String> errors = improvementErrors(batch, before, after);
        if (!errors.isEmpty()) {
            operationResults = rolledBack(operationResults, String.join("; ", errors));
            throw new RepairRejectedException(new RepairResult(false, "ROLLED_BACK_NO_IMPROVEMENT",
                    before, after, operationResults, errors));
        }
        return new RepairResult(true, "APPLIED", before, after, operationResults, List.of());
    }

    private List<OperationResult> rolledBack(List<OperationResult> operationResults, String errorMessage) {
        return operationResults.stream()
                .map(result -> new OperationResult(
                        result.operation(),
                        "ROLLED_BACK",
                        result.beforeSnapshot(),
                        result.afterSnapshot(),
                        errorMessage))
                .toList();
    }

    private OperationResult applyOperation(RepairOperation operation) {
        String operationType = normalizeText(operation.operationType());
        return switch (operationType) {
            case "UPDATE_FIELD" -> updateRecord(operation);
            case "CREATE_RECORD" -> createRecord(operation);
            case "DELETE_RECORD" -> throw new IllegalArgumentException("DELETE_RECORD is disabled by policy in the MVP");
            default -> throw new IllegalArgumentException("Unsupported operation type: " + operation.operationType());
        };
    }

    private OperationResult updateRecord(RepairOperation operation) {
        String entityType = metadataService.normalize(operation.entityType());
        Map<String, Object> before = recordService.getRecord(entityType, operation.entityId());
        switch (entityType) {
            case "Customer" -> {
                Customer customer = customerRepository.findById(operation.entityId())
                        .orElseThrow(() -> notFound(entityType, operation.entityId()));
                assertVersion(operation, customer.getVersion());
                applyCustomerChanges(customer, operation.changes());
                customerRepository.save(customer);
            }
            case "Product" -> {
                Product product = productRepository.findById(operation.entityId())
                        .orElseThrow(() -> notFound(entityType, operation.entityId()));
                assertVersion(operation, product.getVersion());
                applyProductChanges(product, operation.changes());
                productRepository.save(product);
            }
            case "Order" -> {
                CustomerOrder order = orderRepository.findById(operation.entityId())
                        .orElseThrow(() -> notFound(entityType, operation.entityId()));
                assertVersion(operation, order.getVersion());
                applyOrderChanges(order, operation.changes());
                orderRepository.save(order);
            }
            case "OrderLine" -> {
                OrderLine line = orderLineRepository.findById(operation.entityId())
                        .orElseThrow(() -> notFound(entityType, operation.entityId()));
                assertVersion(operation, line.getVersion());
                applyOrderLineChanges(line, operation.changes());
                orderLineRepository.save(line);
            }
            default -> throw new IllegalArgumentException("Unsupported entity type: " + operation.entityType());
        }
        Map<String, Object> after = recordService.getRecord(entityType, operation.entityId());
        return OperationResult.applied(operation, before, after);
    }

    private OperationResult createRecord(RepairOperation operation) {
        String entityType = metadataService.normalize(operation.entityType());
        Map<String, Object> before = Map.of();
        Object created = switch (entityType) {
            case "Customer" -> {
                Customer customer = new Customer();
                applyCustomerChanges(customer, operation.changes());
                if (isBlank(customer.getName())) {
                    customer.setName("Generated customer");
                }
                yield customerRepository.save(customer);
            }
            case "Product" -> {
                Product product = new Product();
                applyProductChanges(product, operation.changes());
                if (isBlank(product.getName())) {
                    product.setName("Generated product");
                }
                yield productRepository.save(product);
            }
            default -> throw new IllegalArgumentException("CREATE_RECORD is only allowed for Customer and Product");
        };
        entityManager.flush();
        Map<String, Object> after = switch (created) {
            case Customer customer -> recordService.getRecord("Customer", customer.getId());
            case Product product -> recordService.getRecord("Product", product.getId());
            default -> Map.of();
        };
        return OperationResult.applied(operation, before, after);
    }

    private void validatePolicy(RepairOperation operation) {
        if (operation == null) {
            throw new IllegalArgumentException("operation must not be null");
        }
        String entityType = metadataService.normalize(operation.entityType());
        String operationType = normalizeText(operation.operationType());
        EntityMetadataService.EntityMetadata metadata = metadataService.get(entityType);
        if (!metadata.allowedOperations().contains(operationType)) {
            throw new IllegalArgumentException(operationType + " is not allowed for " + entityType);
        }
        if (operationType.equals("UPDATE_FIELD")) {
            if (operation.entityId() == null) {
                throw new IllegalArgumentException("UPDATE_FIELD requires entityId");
            }
            if (operation.expectedVersion() == null) {
                throw new IllegalArgumentException("UPDATE_FIELD requires expectedVersion for optimistic locking");
            }
        }
        if (operation.changes().isEmpty()) {
            throw new IllegalArgumentException("changes must not be empty");
        }
        for (String field : operation.changes().keySet()) {
            if (!metadata.mutableFields().contains(field)) {
                throw new IllegalArgumentException("Field " + field + " is not mutable for " + entityType);
            }
        }
    }

    private List<String> improvementErrors(RepairOperationBatch batch, ValidationReport before, ValidationReport after) {
        List<String> errors = new ArrayList<>();
        if (after.totalViolations() > before.totalViolations()) {
            errors.add("The repair batch increased validation violations: before="
                    + before.totalViolations() + ", after=" + after.totalViolations());
        } else if (after.totalViolations() == before.totalViolations() && !resolvedSourceViolation(batch, before, after)) {
            errors.add("The repair batch did not reduce validation violations: before="
                    + before.totalViolations() + ", after=" + after.totalViolations());
        }
        Set<String> beforeCritical = criticalIds(before);
        Set<String> newCritical = criticalIds(after);
        newCritical.removeAll(beforeCritical);
        if (!newCritical.isEmpty()) {
            errors.add("The repair batch introduced new critical violations: " + newCritical);
        }
        return errors;
    }

    private boolean resolvedSourceViolation(RepairOperationBatch batch, ValidationReport before, ValidationReport after) {
        Set<String> sourceViolationIds = batch.operations().stream()
                .flatMap(operation -> operation.sourceViolationIds().stream())
                .collect(Collectors.toSet());
        if (sourceViolationIds.isEmpty()) {
            return false;
        }
        Set<String> beforeIds = before.violations().stream()
                .map(ValidationViolation::violationId)
                .collect(Collectors.toSet());
        Set<String> afterIds = after.violations().stream()
                .map(ValidationViolation::violationId)
                .collect(Collectors.toSet());
        return sourceViolationIds.stream()
                .anyMatch(violationId -> beforeIds.contains(violationId) && !afterIds.contains(violationId));
    }

    private Set<String> criticalIds(ValidationReport report) {
        return report.violations().stream()
                .filter(violation -> violation.severity() == Severity.CRITICAL)
                .map(ValidationViolation::violationId)
                .collect(Collectors.toSet());
    }

    private void applyCustomerChanges(Customer customer, Map<String, Object> changes) {
        changes.forEach((field, value) -> {
            switch (field) {
                case "name" -> customer.setName(text(value));
                case "email" -> customer.setEmail(text(value));
                default -> throw new IllegalArgumentException("Unsupported Customer field: " + field);
            }
        });
    }

    private void applyProductChanges(Product product, Map<String, Object> changes) {
        changes.forEach((field, value) -> {
            switch (field) {
                case "name" -> product.setName(text(value));
                case "sku" -> product.setSku(text(value));
                case "price" -> product.setPrice(decimal(value));
                default -> throw new IllegalArgumentException("Unsupported Product field: " + field);
            }
        });
    }

    private void applyOrderChanges(CustomerOrder order, Map<String, Object> changes) {
        changes.forEach((field, value) -> {
            switch (field) {
                case "customerId" -> order.setCustomer(customer(value));
                case "orderDate" -> order.setOrderDate(date(value));
                case "total" -> order.setTotal(decimal(value));
                default -> throw new IllegalArgumentException("Unsupported Order field: " + field);
            }
        });
    }

    private void applyOrderLineChanges(OrderLine line, Map<String, Object> changes) {
        changes.forEach((field, value) -> {
            switch (field) {
                case "productId" -> line.setProduct(product(value));
                case "lineNumber" -> line.setLineNumber(integer(value));
                case "quantity" -> line.setQuantity(integer(value));
                case "unitPrice" -> line.setUnitPrice(decimal(value));
                default -> throw new IllegalArgumentException("Unsupported OrderLine field: " + field);
            }
        });
    }

    private RepairOperationBatch normalizeBatch(RepairOperationBatch batch) {
        if (batch == null) {
            throw new IllegalArgumentException("batch must not be null");
        }
        return new RepairOperationBatch(
                isBlank(batch.sessionId()) ? "ad-hoc" : batch.sessionId(),
                batch.iterationNumber() == null ? 0 : batch.iterationNumber(),
                batch.operations());
    }

    private void assertVersion(RepairOperation operation, Long currentVersion) {
        if (!Objects.equals(operation.expectedVersion(), currentVersion)) {
            throw new IllegalArgumentException("Optimistic lock mismatch for " + operation.entityType()
                    + " " + operation.entityId() + ": expected=" + operation.expectedVersion()
                    + ", actual=" + currentVersion);
        }
    }

    private IllegalArgumentException notFound(String entityType, Long entityId) {
        return new IllegalArgumentException(entityType + " " + entityId + " was not found");
    }

    private String normalizeText(String value) {
        if (isBlank(value)) {
            throw new IllegalArgumentException("operationType must not be blank");
        }
        return value.trim().toUpperCase();
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private BigDecimal decimal(Object value) {
        if (value == null || String.valueOf(value).isBlank()) {
            return null;
        }
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }
        return new BigDecimal(String.valueOf(value));
    }

    private LocalDate date(Object value) {
        if (value == null || String.valueOf(value).isBlank()) {
            return null;
        }
        if (value instanceof LocalDate localDate) {
            return localDate;
        }
        return LocalDate.parse(String.valueOf(value));
    }

    private int integer(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Integer.parseInt(String.valueOf(value));
    }

    private Customer customer(Object value) {
        Long customerId = id(value, "customerId");
        return customerRepository.findById(customerId)
                .orElseThrow(() -> notFound("Customer", customerId));
    }

    private Product product(Object value) {
        Long productId = id(value, "productId");
        return productRepository.findById(productId)
                .orElseThrow(() -> notFound("Product", productId));
    }

    private Long id(Object value, String fieldName) {
        if (value == null || String.valueOf(value).isBlank()) {
            throw new IllegalArgumentException(fieldName + " must reference an existing record id");
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.valueOf(String.valueOf(value));
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
