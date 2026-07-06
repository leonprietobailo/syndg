package com.leonprieto.unir.tfe.dataset.model.validation;

import com.leonprieto.unir.tfe.dataset.model.domain.Customer;
import com.leonprieto.unir.tfe.dataset.model.domain.CustomerOrder;
import com.leonprieto.unir.tfe.dataset.model.domain.OrderLine;
import com.leonprieto.unir.tfe.dataset.model.domain.Product;
import com.leonprieto.unir.tfe.validation.core.Severity;
import com.leonprieto.unir.tfe.validation.core.ValidationContext;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationRule;
import com.leonprieto.unir.tfe.validation.core.ValidationViolation;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class DatasetValidationRules {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private DatasetValidationRules() {
    }

    public static List<ValidationRule<DatasetSnapshot>> all() {
        return catalog().stream()
                .map(ValidationRuleDefinition::rule)
                .toList();
    }

    public static List<ValidationRuleDefinition> catalog() {
        return List.of(
                entity("Customer", customerEmailRequired()),
                entity("Customer", customerEmailFormat()),
                entity("Product", productSkuRequired()),
                list("Product", productSkuUnique()),
                entity("Product", productPricePositive()),
                entity("Order", orderCustomerRequired()),
                entity("Order", orderDateNotFuture()),
                entity("OrderLine", orderLineProductRequired()),
                entity("OrderLine", orderLineQuantityPositive()),
                list("OrderLine", orderLineSequenceContiguous()),
                entity("Order", orderTotalMatchesLines()));
    }

    public static List<ValidationRule<DatasetSnapshot>> rulesFor(String entityType, ValidationKind validationKind) {
        ValidationKind effectiveKind = validationKind == null ? ValidationKind.ENTITY : validationKind;
        return catalog().stream()
                .filter(definition -> definition.entityType().equals(entityType))
                .filter(definition -> definition.validationKind() == effectiveKind)
                .map(ValidationRuleDefinition::rule)
                .toList();
    }

    private static ValidationRuleDefinition entity(String entityType, ValidationRule<DatasetSnapshot> rule) {
        return new ValidationRuleDefinition(entityType, ValidationKind.ENTITY, rule);
    }

    private static ValidationRuleDefinition list(String entityType, ValidationRule<DatasetSnapshot> rule) {
        return new ValidationRuleDefinition(entityType, ValidationKind.LIST, rule);
    }

    private static ValidationRule<DatasetSnapshot> customerEmailRequired() {
        return new SimpleRule("CUSTOMER_EMAIL_REQUIRED", "Every customer must have an email.") {
            @Override
            public List<ValidationViolation> validate(DatasetSnapshot snapshot, ValidationContext context) {
                return snapshot.customers().stream()
                        .filter(customer -> blank(customer.getEmail()))
                        .map(customer -> violation("Customer", customer.getId(), ruleId(), "email",
                                customer.getEmail(), "Customer " + customer.getId() + " has no email.",
                                "Set a valid email address for this customer."))
                        .toList();
            }
        };
    }

    private static ValidationRule<DatasetSnapshot> customerEmailFormat() {
        return new SimpleRule("CUSTOMER_EMAIL_FORMAT", "Customer emails must use a valid format.") {
            @Override
            public List<ValidationViolation> validate(DatasetSnapshot snapshot, ValidationContext context) {
                return snapshot.customers().stream()
                        .filter(customer -> !blank(customer.getEmail()))
                        .filter(customer -> !EMAIL_PATTERN.matcher(customer.getEmail()).matches())
                        .map(customer -> violation("Customer", customer.getId(), ruleId(), "email",
                                customer.getEmail(), "Customer " + customer.getId() + " has an invalid email.",
                                "Replace it with a syntactically valid email address."))
                        .toList();
            }
        };
    }

    private static ValidationRule<DatasetSnapshot> productSkuRequired() {
        return new SimpleRule("PRODUCT_SKU_REQUIRED", "Every product must have a SKU.") {
            @Override
            public List<ValidationViolation> validate(DatasetSnapshot snapshot, ValidationContext context) {
                return snapshot.products().stream()
                        .filter(product -> blank(product.getSku()))
                        .map(product -> violation("Product", product.getId(), ruleId(), "sku",
                                product.getSku(), "Product " + product.getId() + " has no SKU.",
                                "Set a non-empty unique SKU."))
                        .toList();
            }
        };
    }

    private static ValidationRule<DatasetSnapshot> productSkuUnique() {
        return new SimpleRule("PRODUCT_SKU_UNIQUE", "Product SKUs must be unique.") {
            @Override
            public List<ValidationViolation> validate(DatasetSnapshot snapshot, ValidationContext context) {
                Map<String, List<Product>> bySku = new LinkedHashMap<>();
                for (Product product : snapshot.products()) {
                    if (!blank(product.getSku())) {
                        bySku.computeIfAbsent(product.getSku().trim().toUpperCase(Locale.ROOT), ignored -> new ArrayList<>())
                                .add(product);
                    }
                }
                return bySku.values().stream()
                        .filter(products -> products.size() > 1)
                        .flatMap(products -> products.stream()
                                .map(product -> violation("Product", product.getId(), ruleId(), "sku",
                                        product.getSku(), "SKU '" + product.getSku() + "' is used by multiple products.",
                                        "Set a SKU that is unique across all products.")))
                        .toList();
            }
        };
    }

    private static ValidationRule<DatasetSnapshot> productPricePositive() {
        return new SimpleRule("PRODUCT_PRICE_POSITIVE", "Product prices must be positive.") {
            @Override
            public List<ValidationViolation> validate(DatasetSnapshot snapshot, ValidationContext context) {
                return snapshot.products().stream()
                        .filter(product -> product.getPrice() == null || product.getPrice().compareTo(BigDecimal.ZERO) <= 0)
                        .map(product -> violation("Product", product.getId(), ruleId(), "price",
                                product.getPrice(), "Product " + product.getId() + " has a non-positive price.",
                                "Set a monetary value greater than zero."))
                        .toList();
            }
        };
    }

    private static ValidationRule<DatasetSnapshot> orderCustomerRequired() {
        return new SimpleRule("ORDER_CUSTOMER_REQUIRED", "Every order must reference a customer.") {
            @Override
            public List<ValidationViolation> validate(DatasetSnapshot snapshot, ValidationContext context) {
                return snapshot.orders().stream()
                        .filter(order -> order.getCustomer() == null)
                        .map(order -> violation("Order", order.getId(), ruleId(), "customerId",
                                null, "Order " + order.getId() + " has no customer.",
                                "Attach the order to an existing customer."))
                        .toList();
            }
        };
    }

    private static ValidationRule<DatasetSnapshot> orderDateNotFuture() {
        return new SimpleRule("ORDER_DATE_NOT_FUTURE", "Order date must not be in the future.") {
            @Override
            public List<ValidationViolation> validate(DatasetSnapshot snapshot, ValidationContext context) {
                LocalDate today = LocalDate.now(context.clock());
                return snapshot.orders().stream()
                        .filter(order -> order.getOrderDate() != null && order.getOrderDate().isAfter(today))
                        .map(order -> violation("Order", order.getId(), ruleId(), "orderDate",
                                order.getOrderDate(), "Order " + order.getId() + " is dated in the future.",
                                "Move the order date to today or an earlier date."))
                        .toList();
            }
        };
    }

    private static ValidationRule<DatasetSnapshot> orderLineProductRequired() {
        return new SimpleRule("ORDER_LINE_PRODUCT_REQUIRED", "Every order line must reference a product.") {
            @Override
            public List<ValidationViolation> validate(DatasetSnapshot snapshot, ValidationContext context) {
                return snapshot.orderLines().stream()
                        .filter(line -> line.getProduct() == null)
                        .map(line -> violation("OrderLine", line.getId(), ruleId(), "productId",
                                null, "Order line " + line.getId() + " has no product.",
                                "Attach the line to an existing product."))
                        .toList();
            }
        };
    }

    private static ValidationRule<DatasetSnapshot> orderLineQuantityPositive() {
        return new SimpleRule("ORDER_LINE_QUANTITY_POSITIVE", "Order line quantity must be positive.") {
            @Override
            public List<ValidationViolation> validate(DatasetSnapshot snapshot, ValidationContext context) {
                return snapshot.orderLines().stream()
                        .filter(line -> line.getQuantity() <= 0)
                        .map(line -> violation("OrderLine", line.getId(), ruleId(), "quantity",
                                line.getQuantity(), "Order line " + line.getId() + " has a non-positive quantity.",
                                "Set quantity to an integer greater than zero."))
                        .toList();
            }
        };
    }

    private static ValidationRule<DatasetSnapshot> orderLineSequenceContiguous() {
        return new SimpleRule("ORDER_LINE_SEQUENCE_CONTIGUOUS",
                "Order lines must be numbered 1..N within each order.") {
            @Override
            public List<ValidationViolation> validate(DatasetSnapshot snapshot, ValidationContext context) {
                List<ValidationViolation> violations = new ArrayList<>();
                for (CustomerOrder order : snapshot.orders()) {
                    List<OrderLine> lines = order.getLines().stream()
                            .sorted(Comparator
                                    .comparingInt(OrderLine::getLineNumber)
                                    .thenComparing(line -> line.getId() == null ? Long.MAX_VALUE : line.getId()))
                            .toList();
                    if (lines.isEmpty() || sequenceIsContiguous(lines)) {
                        continue;
                    }
                    int expectedMax = lines.size();
                    String orderId = String.valueOf(order.getId());
                    String hint = "Renumber all lines for order " + orderId
                            + " so lineNumber values are exactly 1.." + expectedMax
                            + " with no gaps or duplicates.";
                    for (OrderLine line : lines) {
                        violations.add(violation("OrderLine", line.getId(), ruleId(), "lineNumber",
                                "orderId=" + orderId + ",lineNumber=" + line.getLineNumber(),
                                "Order " + orderId + " has non-contiguous order line numbering.",
                                hint));
                    }
                }
                return violations;
            }

            private boolean sequenceIsContiguous(List<OrderLine> lines) {
                boolean[] seen = new boolean[lines.size() + 1];
                for (OrderLine line : lines) {
                    int lineNumber = line.getLineNumber();
                    if (lineNumber < 1 || lineNumber > lines.size() || seen[lineNumber]) {
                        return false;
                    }
                    seen[lineNumber] = true;
                }
                return true;
            }
        };
    }

    private static ValidationRule<DatasetSnapshot> orderTotalMatchesLines() {
        return new SimpleRule("ORDER_TOTAL_MATCHES_LINES", "Order total must equal the sum of its lines.") {
            @Override
            public List<ValidationViolation> validate(DatasetSnapshot snapshot, ValidationContext context) {
                return snapshot.orders().stream()
                        .filter(order -> order.getTotal() == null || normalize(order.getTotal()).compareTo(lineTotal(order)) != 0)
                        .map(order -> {
                            BigDecimal expected = lineTotal(order);
                            String current = "actual=" + value(order.getTotal()) + ", expected=" + expected;
                            return violation("Order", order.getId(), ruleId(), "total", current,
                                    "Order " + order.getId() + " total does not match its lines.",
                                    "Set total to " + expected + ".");
                        })
                        .toList();
            }
        };
    }

    private static ValidationViolation violation(
            String entityType,
            Object entityId,
            String ruleId,
            String fieldPath,
            Object currentValue,
            String message,
            String repairHint) {
        return ValidationViolation.of(entityType, entityId, ruleId, Severity.ERROR, fieldPath, currentValue, message, repairHint);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static BigDecimal lineTotal(CustomerOrder order) {
        return order.getLines().stream()
                .map(line -> value(line.getUnitPrice()).multiply(BigDecimal.valueOf(line.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal value(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : normalize(amount);
    }

    private static BigDecimal normalize(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private abstract static class SimpleRule implements ValidationRule<DatasetSnapshot> {
        private final String ruleId;
        private final String description;

        private SimpleRule(String ruleId, String description) {
            this.ruleId = ruleId;
            this.description = description;
        }

        @Override
        public String ruleId() {
            return ruleId;
        }

        @Override
        public String description() {
            return description;
        }
    }

    public record ValidationRuleDefinition(
            String entityType,
            ValidationKind validationKind,
            ValidationRule<DatasetSnapshot> rule) {

        public ValidationRuleDefinition {
            if (entityType == null || entityType.isBlank()) {
                throw new IllegalArgumentException("entityType must not be blank");
            }
            validationKind = validationKind == null ? ValidationKind.ENTITY : validationKind;
            if (rule == null) {
                throw new IllegalArgumentException("rule must not be null");
            }
        }

        public String ruleId() {
            return rule.ruleId();
        }

        public String description() {
            return rule.description();
        }
    }
}
