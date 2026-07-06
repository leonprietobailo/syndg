package com.leonprieto.unir.tfe.dataset.model.validation;

import static org.assertj.core.api.Assertions.assertThat;

import com.leonprieto.unir.tfe.dataset.model.domain.Customer;
import com.leonprieto.unir.tfe.dataset.model.domain.CustomerOrder;
import com.leonprieto.unir.tfe.dataset.model.domain.OrderLine;
import com.leonprieto.unir.tfe.dataset.model.domain.Product;
import com.leonprieto.unir.tfe.validation.core.ValidationContext;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import com.leonprieto.unir.tfe.validation.core.ValidationRule;
import com.leonprieto.unir.tfe.validation.core.ValidationRunner;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class DatasetValidationRulesTest {

    @Test
    void detectsCustomerEmailAndProductPriceErrors() {
        Customer customer = new Customer();
        customer.setName("Alice");
        customer.setEmail("not-an-email");
        Product product = new Product();
        product.setName("Broken");
        product.setSku("SKU-1");
        product.setPrice(BigDecimal.ZERO);
        DatasetSnapshot snapshot = new DatasetSnapshot(List.of(customer), List.of(product), List.of(), List.of());

        ValidationReport report = new ValidationRunner<DatasetSnapshot>().run(
                DatasetValidationRules.all(),
                snapshot,
                new ValidationContext(Clock.fixed(Instant.parse("2026-05-16T00:00:00Z"), ZoneOffset.UTC)));

        assertThat(report.violations())
                .extracting("ruleId")
                .contains("CUSTOMER_EMAIL_FORMAT", "PRODUCT_PRICE_POSITIVE");
    }

    @Test
    void classifiesListValidations() {
        assertThat(DatasetValidationRules.catalog())
                .filteredOn(definition -> definition.ruleId().equals("PRODUCT_SKU_UNIQUE"))
                .singleElement()
                .satisfies(definition -> {
                    assertThat(definition.entityType()).isEqualTo("Product");
                    assertThat(definition.validationKind()).isEqualTo(ValidationKind.LIST);
                });

        assertThat(DatasetValidationRules.catalog())
                .filteredOn(definition -> definition.ruleId().equals("ORDER_LINE_SEQUENCE_CONTIGUOUS"))
                .singleElement()
                .satisfies(definition -> {
                    assertThat(definition.entityType()).isEqualTo("OrderLine");
                    assertThat(definition.validationKind()).isEqualTo(ValidationKind.LIST);
                });

        assertThat(DatasetValidationRules.catalog())
                .filteredOn(definition -> !definition.ruleId().equals("PRODUCT_SKU_UNIQUE"))
                .filteredOn(definition -> !definition.ruleId().equals("ORDER_LINE_SEQUENCE_CONTIGUOUS"))
                .extracting(DatasetValidationRules.ValidationRuleDefinition::validationKind)
                .containsOnly(ValidationKind.ENTITY);
    }

    @Test
    void acceptsValidOrderLineSequences() {
        CustomerOrder order = orderWithLineNumbers(1, 2, 3);

        ValidationReport report = validateOrderLineSequences(new DatasetSnapshot(List.of(), List.of(), List.of(order), order.getLines()));

        assertThat(report.violations()).isEmpty();
    }

    @Test
    void detectsDuplicateOrderLineNumbers() {
        CustomerOrder order = orderWithLineNumbers(1, 1, 3);

        ValidationReport report = validateOrderLineSequences(new DatasetSnapshot(List.of(), List.of(), List.of(order), order.getLines()));

        assertThat(report.violations())
                .extracting("ruleId")
                .containsOnly("ORDER_LINE_SEQUENCE_CONTIGUOUS");
        assertThat(report.violations()).hasSize(3);
    }

    @Test
    void detectsGappedOrderLineNumbers() {
        CustomerOrder order = orderWithLineNumbers(1, 2, 4);

        ValidationReport report = validateOrderLineSequences(new DatasetSnapshot(List.of(), List.of(), List.of(order), order.getLines()));

        assertThat(report.violations()).hasSize(3);
    }

    @Test
    void detectsZeroAndNegativeOrderLineNumbers() {
        CustomerOrder order = orderWithLineNumbers(0, -1, 2);

        ValidationReport report = validateOrderLineSequences(new DatasetSnapshot(List.of(), List.of(), List.of(order), order.getLines()));

        assertThat(report.violations()).hasSize(3);
    }

    @Test
    void validatesOrderLineSequencesPerParentOrder() {
        CustomerOrder validOrder = orderWithLineNumbers(1, 2, 3);
        CustomerOrder invalidOrder = orderWithLineNumbers(1, 1, 2);
        List<OrderLine> lines = new java.util.ArrayList<>();
        lines.addAll(validOrder.getLines());
        lines.addAll(invalidOrder.getLines());

        ValidationReport report = validateOrderLineSequences(
                new DatasetSnapshot(List.of(), List.of(), List.of(validOrder, invalidOrder), lines));

        assertThat(report.violations()).hasSize(3);
    }

    private ValidationReport validateOrderLineSequences(DatasetSnapshot snapshot) {
        List<ValidationRule<DatasetSnapshot>> rules = DatasetValidationRules.rulesFor("OrderLine", ValidationKind.LIST);
        return new ValidationRunner<DatasetSnapshot>().run(
                rules,
                snapshot,
                new ValidationContext(Clock.fixed(Instant.parse("2026-05-16T00:00:00Z"), ZoneOffset.UTC)));
    }

    private CustomerOrder orderWithLineNumbers(int... lineNumbers) {
        CustomerOrder order = new CustomerOrder();
        for (int lineNumber : lineNumbers) {
            OrderLine line = new OrderLine();
            line.setLineNumber(lineNumber);
            line.setQuantity(1);
            line.setUnitPrice(BigDecimal.ONE);
            order.addLine(line);
        }
        return order;
    }
}
