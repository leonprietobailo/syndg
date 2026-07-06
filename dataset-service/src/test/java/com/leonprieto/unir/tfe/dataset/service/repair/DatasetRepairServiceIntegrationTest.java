package com.leonprieto.unir.tfe.dataset.service.repair;

import static org.assertj.core.api.Assertions.assertThat;

import com.leonprieto.unir.tfe.dataset.model.domain.CustomerOrder;
import com.leonprieto.unir.tfe.dataset.model.domain.OrderLine;
import com.leonprieto.unir.tfe.dataset.model.domain.Product;
import com.leonprieto.unir.tfe.dataset.model.repository.CustomerRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.CustomerOrderRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.OrderLineRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.ProductRepository;
import com.leonprieto.unir.tfe.dataset.service.DatasetServiceApplication;
import com.leonprieto.unir.tfe.dataset.service.api.ListValidationIssueContext;
import com.leonprieto.unir.tfe.dataset.service.api.RepairLogDto;
import com.leonprieto.unir.tfe.dataset.service.api.RepairOperation;
import com.leonprieto.unir.tfe.dataset.service.api.RepairOperationBatch;
import com.leonprieto.unir.tfe.dataset.service.api.RepairResult;
import com.leonprieto.unir.tfe.dataset.service.api.RepairSessionDto;
import com.leonprieto.unir.tfe.dataset.service.api.ScopedRepairOperationBatch;
import com.leonprieto.unir.tfe.dataset.service.api.ScopedRepairResult;
import com.leonprieto.unir.tfe.dataset.service.validation.ValidationFacade;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import com.leonprieto.unir.tfe.validation.core.ValidationTarget;
import com.leonprieto.unir.tfe.validation.core.ValidationViolation;
import com.leonprieto.unir.tfe.validation.core.ValidationWorkItem;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

@SpringBootTest(classes = DatasetServiceApplication.class, properties = {
        "debug=false",
        "logging.level.root=WARN",
        "spring.main.log-startup-info=false",
        "spring.jpa.open-in-view=false",
        "spring.datasource.url=jdbc:h2:mem:dataset-repair-test;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class DatasetRepairServiceIntegrationTest {

    @Autowired
    private DatasetRepairService repairService;

    @Autowired
    private DatasetRecordService recordService;

    @Autowired
    private RepairAuditService auditService;

    @Autowired
    private ValidationFacade validationFacade;

    @Autowired
    private CustomerOrderRepository orderRepository;

    @Autowired
    private OrderLineRepository orderLineRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    void appliesPolicyCheckedOperationWhenValidationImproves() {
        ValidationReport before = validationFacade.runAll();
        RepairSessionDto session = repairService.createSession("integration-test");
        Map<String, Object> customer = recordService.getRecord("Customer", 1L);

        RepairResult result = repairService.applyOperations(new RepairOperationBatch(session.id(), 1, List.of(
                new RepairOperation(
                        "UPDATE_FIELD",
                        "Customer",
                        1L,
                        ((Number) customer.get("version")).longValue(),
                        Map.of("email", "alice@example.com"),
                        "Fix missing email",
                        List.of(before.violations().getFirst().violationId())))));

        assertThat(result.accepted()).isTrue();
        assertThat(result.afterReport().totalViolations()).isLessThan(result.beforeReport().totalViolations());
        assertThat(recordService.getRecord("Customer", 1L)).containsEntry("email", "alice@example.com");
    }

    @Test
    void rollsBackAndAuditsOperationWhenValidationDoesNotImprove() {
        RepairSessionDto session = repairService.createSession("rollback-test");
        Map<String, Object> customer = recordService.getRecord("Customer", 1L);

        RepairResult result = repairService.applyOperations(new RepairOperationBatch(session.id(), 1, List.of(
                new RepairOperation(
                        "UPDATE_FIELD",
                        "Customer",
                        1L,
                        ((Number) customer.get("version")).longValue(),
                        Map.of("name", "Renamed Alice"),
                        "Change that does not fix any validation",
                        List.of()))));

        RepairLogDto log = auditService.getLog(session.id());
        assertThat(result.accepted()).isFalse();
        assertThat(result.status()).isEqualTo("ROLLED_BACK_NO_IMPROVEMENT");
        assertThat(recordService.getRecord("Customer", 1L)).containsEntry("name", "Alice Example");
        assertThat(log.operations()).hasSize(1);
        assertThat(log.operations().getFirst().status()).isEqualTo("ROLLED_BACK");
    }

    @Test
    void returnsOneScopedEntityIssueAndOnePagedListIssueContext() {
        ValidationWorkItem entityIssue = validationFacade.nextIssue("Customer", ValidationKind.ENTITY);
        ValidationWorkItem listIssue = validationFacade.nextIssue("Product", ValidationKind.LIST);
        ListValidationIssueContext context = validationFacade.listIssueContext(
                "Product",
                listIssue.target().ruleId(),
                listIssue.target().groupKey(),
                0,
                1);

        assertThat(entityIssue.target().validationKind()).isEqualTo(ValidationKind.ENTITY);
        assertThat(entityIssue.sampleEntityIds()).hasSize(1);
        assertThat(listIssue.target().validationKind()).isEqualTo(ValidationKind.LIST);
        assertThat(listIssue.affectedCount()).isEqualTo(2);
        assertThat(context.records()).hasSize(1);
        assertThat(context.totalRecords()).isEqualTo(2);
        assertThat(context.hasMore()).isTrue();
    }

    @Test
    void returnsPagedOrderLineSequenceListIssueContext() {
        ValidationWorkItem listIssue = validationFacade.nextIssue("OrderLine", ValidationKind.LIST);
        ListValidationIssueContext context = validationFacade.listIssueContext(
                "OrderLine",
                listIssue.target().ruleId(),
                listIssue.target().groupKey(),
                0,
                2);

        assertThat(listIssue.target().validationKind()).isEqualTo(ValidationKind.LIST);
        assertThat(listIssue.target().ruleId()).isEqualTo("ORDER_LINE_SEQUENCE_CONTIGUOUS");
        assertThat(listIssue.affectedCount()).isEqualTo(5);
        assertThat(context.records()).hasSize(2);
        assertThat(context.totalRecords()).isEqualTo(5);
        assertThat(context.hasMore()).isTrue();
        assertThat(context.records())
                .extracting(record -> record.get("orderId"))
                .containsOnly(context.records().getFirst().get("orderId"));
    }

    @Test
    void appliesScopedListOperationWhenValidationImproves() {
        RepairSessionDto session = repairService.createSession("scoped-list-test");
        ValidationWorkItem workItem = validationFacade.nextIssue("Product", ValidationKind.LIST);
        Long productId = Long.valueOf(workItem.sampleEntityIds().getFirst());
        Map<String, Object> product = recordService.getRecord("Product", productId);

        ScopedRepairResult result = repairService.applyScopedOperations(new ScopedRepairOperationBatch(
                session.id(),
                1,
                workItem.target(),
                List.of(new RepairOperation(
                        "UPDATE_FIELD",
                        "Product",
                        productId,
                        ((Number) product.get("version")).longValue(),
                        Map.of("sku", "SKU-SCOPED-" + productId),
                        "Fix duplicate SKU group",
                        workItem.sampleViolationIds()))));

        assertThat(result.accepted()).isTrue();
        assertThat(result.beforeSummary().totalViolations()).isGreaterThan(result.afterSummary().totalViolations());
        assertThat(result.target()).isEqualTo(workItem.target());
    }

    @Test
    void rejectsScopedListOperationWhenValidationDoesNotImprove() {
        RepairSessionDto session = repairService.createSession("scoped-list-rollback-test");
        ValidationWorkItem workItem = validationFacade.nextIssue("Product", ValidationKind.LIST);
        Long productId = Long.valueOf(workItem.sampleEntityIds().getFirst());
        Map<String, Object> product = recordService.getRecord("Product", productId);

        ScopedRepairResult result = repairService.applyScopedOperations(new ScopedRepairOperationBatch(
                session.id(),
                1,
                workItem.target(),
                List.of(new RepairOperation(
                        "UPDATE_FIELD",
                        "Product",
                        productId,
                        ((Number) product.get("version")).longValue(),
                        Map.of("name", "Renamed duplicate product"),
                        "Change that does not fix the duplicate SKU group",
                        workItem.sampleViolationIds()))));

        assertThat(result.accepted()).isFalse();
        assertThat(result.status()).isEqualTo("ROLLED_BACK_NO_IMPROVEMENT");
    }

    @Test
    void appliesScopedOrderCustomerRepairWhenValidationImproves() {
        CustomerOrder order = new CustomerOrder();
        order.setOrderDate(LocalDate.now().minusDays(1));
        order.setTotal(BigDecimal.ZERO);
        CustomerOrder savedOrder = orderRepository.saveAndFlush(order);
        Long orderId = savedOrder.getId();

        RepairSessionDto session = repairService.createSession("scoped-order-customer-test");
        Map<String, Object> orderRecord = recordService.getRecord("Order", orderId);
        ValidationViolation violation = validationFacade.runAll().violations().stream()
                .filter(candidate -> candidate.ruleId().equals("ORDER_CUSTOMER_REQUIRED"))
                .filter(candidate -> candidate.entityId().equals(String.valueOf(orderId)))
                .findFirst()
                .orElseThrow();

        ScopedRepairResult result = repairService.applyScopedOperations(new ScopedRepairOperationBatch(
                session.id(),
                1,
                new ValidationTarget("Order", ValidationKind.ENTITY, violation.ruleId(), violation.entityId(), ""),
                List.of(new RepairOperation(
                        "UPDATE_FIELD",
                        "Order",
                        orderId,
                        ((Number) orderRecord.get("version")).longValue(),
                        Map.of("customerId", 1L),
                        "Attach order to an existing customer",
                        List.of(violation.violationId())))));

        assertThat(result.accepted()).isTrue();
        assertThat(result.beforeSummary().totalViolations()).isGreaterThan(result.afterSummary().totalViolations());
        assertThat(recordService.getRecord("Order", orderId)).containsEntry("customerId", 1L);
    }

    @Test
    void appliesScopedOrderLineProductRepairWhenValidationImproves() {
        CustomerOrder order = orderRepository.findById(1L).orElseThrow();
        OrderLine line = new OrderLine();
        line.setOrder(order);
        line.setLineNumber(order.getLines().size() + 1);
        line.setQuantity(1);
        line.setUnitPrice(BigDecimal.ONE);
        OrderLine savedLine = orderLineRepository.saveAndFlush(line);
        Long lineId = savedLine.getId();

        RepairSessionDto session = repairService.createSession("scoped-order-line-product-test");
        Map<String, Object> lineRecord = recordService.getRecord("OrderLine", lineId);
        ValidationViolation violation = validationFacade.runAll().violations().stream()
                .filter(candidate -> candidate.ruleId().equals("ORDER_LINE_PRODUCT_REQUIRED"))
                .filter(candidate -> candidate.entityId().equals(String.valueOf(lineId)))
                .findFirst()
                .orElseThrow();

        ScopedRepairResult result = repairService.applyScopedOperations(new ScopedRepairOperationBatch(
                session.id(),
                1,
                new ValidationTarget("OrderLine", ValidationKind.ENTITY, violation.ruleId(), violation.entityId(), ""),
                List.of(new RepairOperation(
                        "UPDATE_FIELD",
                        "OrderLine",
                        lineId,
                        ((Number) lineRecord.get("version")).longValue(),
                        Map.of("productId", 1L),
                        "Attach order line to an existing product",
                        List.of(violation.violationId())))));

        assertThat(result.accepted()).isTrue();
        assertThat(result.beforeSummary().totalViolations()).isGreaterThan(result.afterSummary().totalViolations());
        assertThat(recordService.getRecord("OrderLine", lineId)).containsEntry("productId", 1L);
    }

    @Test
    void acceptsScopedRepairWhenSourceViolationIsResolvedWithSameGlobalCount() {
        Product product = productRepository.findById(1L).orElseThrow();
        CustomerOrder order = new CustomerOrder();
        order.setCustomer(customerRepository.findById(1L).orElseThrow());
        order.setOrderDate(LocalDate.now().minusDays(1));
        order.setTotal(new BigDecimal("-10.00"));
        OrderLine line = new OrderLine();
        line.setProduct(product);
        line.setLineNumber(1);
        line.setQuantity(-1);
        line.setUnitPrice(new BigDecimal("10.00"));
        order.addLine(line);
        CustomerOrder savedOrder = orderRepository.saveAndFlush(order);
        Long lineId = savedOrder.getLines().getFirst().getId();

        RepairSessionDto session = repairService.createSession("same-count-source-resolved-test");
        Map<String, Object> lineRecord = recordService.getRecord("OrderLine", lineId);
        ValidationViolation violation = validationFacade.runAll().violations().stream()
                .filter(candidate -> candidate.ruleId().equals("ORDER_LINE_QUANTITY_POSITIVE"))
                .filter(candidate -> candidate.entityId().equals(String.valueOf(lineId)))
                .findFirst()
                .orElseThrow();

        ScopedRepairResult result = repairService.applyScopedOperations(new ScopedRepairOperationBatch(
                session.id(),
                1,
                new ValidationTarget("OrderLine", ValidationKind.ENTITY, violation.ruleId(), violation.entityId(), ""),
                List.of(new RepairOperation(
                        "UPDATE_FIELD",
                        "OrderLine",
                        lineId,
                        ((Number) lineRecord.get("version")).longValue(),
                        Map.of("quantity", 1),
                        "Repair non-positive quantity",
                        List.of(violation.violationId())))));

        assertThat(result.accepted()).isTrue();
        assertThat(result.beforeSummary().totalViolations()).isEqualTo(result.afterSummary().totalViolations());
        assertThat(recordService.getRecord("OrderLine", lineId)).containsEntry("quantity", 1);
    }

    @Test
    void appliesScopedOrderLineSequenceRepairWithMultipleOperations() {
        RepairSessionDto session = repairService.createSession("scoped-order-line-sequence-test");
        ValidationWorkItem workItem = validationFacade.nextIssue("OrderLine", ValidationKind.LIST);
        ListValidationIssueContext context = validationFacade.listIssueContext(
                "OrderLine",
                workItem.target().ruleId(),
                workItem.target().groupKey(),
                0,
                50);

        List<RepairOperation> operations = new java.util.ArrayList<>();
        for (int index = 0; index < context.records().size(); index++) {
            Map<String, Object> line = context.records().get(index);
            operations.add(new RepairOperation(
                    "UPDATE_FIELD",
                    "OrderLine",
                    ((Number) line.get("id")).longValue(),
                    ((Number) line.get("version")).longValue(),
                    Map.of("lineNumber", index + 1),
                    "Renumber order line sequence",
                    workItem.sampleViolationIds()));
        }

        ScopedRepairResult result = repairService.applyScopedOperations(new ScopedRepairOperationBatch(
                session.id(),
                1,
                workItem.target(),
                operations));

        assertThat(result.accepted()).isTrue();
        assertThat(result.beforeSummary().totalViolations()).isGreaterThan(result.afterSummary().totalViolations());
        assertThat(result.target()).isEqualTo(workItem.target());
    }

    @Test
    void rejectsScopedOrderLineSequenceChangeWhenValidationDoesNotImprove() {
        RepairSessionDto session = repairService.createSession("scoped-order-line-sequence-rollback-test");
        ValidationWorkItem workItem = validationFacade.nextIssue("OrderLine", ValidationKind.LIST);
        Long lineId = Long.valueOf(workItem.sampleEntityIds().getFirst());
        Map<String, Object> line = recordService.getRecord("OrderLine", lineId);

        ScopedRepairResult result = repairService.applyScopedOperations(new ScopedRepairOperationBatch(
                session.id(),
                1,
                workItem.target(),
                List.of(new RepairOperation(
                        "UPDATE_FIELD",
                        "OrderLine",
                        lineId,
                        ((Number) line.get("version")).longValue(),
                        Map.of("unitPrice", line.get("unitPrice")),
                        "Change that does not fix the order line sequence",
                        workItem.sampleViolationIds()))));

        assertThat(result.accepted()).isFalse();
        assertThat(result.status()).isEqualTo("ROLLED_BACK_NO_IMPROVEMENT");
    }
}
