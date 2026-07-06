package com.leonprieto.unir.tfe.dataset.service.initialization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.leonprieto.unir.tfe.dataset.model.domain.Customer;
import com.leonprieto.unir.tfe.dataset.model.domain.CustomerOrder;
import com.leonprieto.unir.tfe.dataset.model.domain.OrderLine;
import com.leonprieto.unir.tfe.dataset.model.domain.Product;
import com.leonprieto.unir.tfe.dataset.model.repository.CustomerOrderRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.CustomerRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.OrderLineRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.ProductRepository;
import com.leonprieto.unir.tfe.dataset.service.DatasetServiceApplication;
import com.leonprieto.unir.tfe.dataset.service.api.RandomDatasetInitializationRequest;
import com.leonprieto.unir.tfe.dataset.service.api.RandomDatasetInitializationResult;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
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
        "spring.datasource.url=jdbc:h2:mem:dataset-initialization-test;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class RandomDatasetInitializationServiceIntegrationTest {

    @Autowired
    private RandomDatasetInitializationService initializationService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CustomerOrderRepository orderRepository;

    @Autowired
    private OrderLineRepository orderLineRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EntityManager entityManager;

    @Test
    void resetsExistingDatasetAndCreatesRequestedCounts() {
        assertThat(customerRepository.count()).isGreaterThan(0);

        RandomDatasetInitializationResult result = initializationService.initialize(
                request(3, 2, 4, 9));

        assertThat(customerRepository.count()).isEqualTo(3);
        assertThat(productRepository.count()).isEqualTo(2);
        assertThat(orderRepository.count()).isEqualTo(4);
        assertThat(orderLineRepository.count()).isEqualTo(9);
        assertThat(result.requestedCounts().total()).isEqualTo(18);
        assertThat(result.createdCounts().total()).isEqualTo(18);
        assertThat(result.validationSummary()).isNotNull();
        assertThat(result.seed()).isBetween(0L, 9_007_199_254_740_991L);
        assertThat(result.referenceDate()).isNotNull();
    }

    @Test
    void canResetDatasetToEmpty() {
        initializationService.initialize(request(0, 0, 0, 0));

        assertThat(customerRepository.count()).isZero();
        assertThat(productRepository.count()).isZero();
        assertThat(orderRepository.count()).isZero();
        assertThat(orderLineRepository.count()).isZero();
    }

    @Test
    void assignsForeignKeysWhenParentRecordsExist() {
        initializationService.initialize(request(60, 40, 80, 200));

        assertThat(orderRepository.findAll())
                .extracting(CustomerOrder::getCustomer)
                .anySatisfy(customer -> assertThat(customer).isNotNull());
        assertThat(orderLineRepository.findAll())
                .extracting(OrderLine::getOrder)
                .allSatisfy(order -> assertThat(order).isNotNull());
        assertThat(orderLineRepository.findAll())
                .extracting(OrderLine::getProduct)
                .anySatisfy(product -> assertThat(product).isNotNull());
    }

    @Test
    void skipsOrderLinesWhenOrdersAreUnavailable() {
        RandomDatasetInitializationResult result = initializationService.initialize(
                request(0, 0, 0, 3));

        assertThat(result.createdCounts().orderLineCount()).isZero();
        assertThat(result.warnings())
                .contains("No OrderLine records were generated because no Order records were generated.");
        assertThat(orderLineRepository.findAll()).isEmpty();
    }

    @Test
    void orderLineOrderForeignKeyIsNotNullableInGeneratedSchema() {
        Object nullable = entityManager.createNativeQuery("""
                        SELECT IS_NULLABLE
                        FROM INFORMATION_SCHEMA.COLUMNS
                        WHERE TABLE_NAME = 'ORDER_LINES' AND COLUMN_NAME = 'ORDER_ID'
                        """)
                .getSingleResult();

        assertThat(nullable).isEqualTo("NO");
    }

    @Test
    void rejectsInvalidCountsWithoutMutatingExistingDataset() {
        long customersBefore = customerRepository.count();
        long productsBefore = productRepository.count();

        assertThatThrownBy(() -> initializationService.initialize(
                request(-1, 0, 0, 0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("customerCount must be >= 0");
        assertThatThrownBy(() -> initializationService.initialize(
                request(10_001, 0, 0, 0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("customerCount must be <= 10000");
        assertThatThrownBy(() -> initializationService.initialize(
                new RandomDatasetInitializationRequest(1, 1, 1, 1, -1L, LocalDate.of(2026, 1, 1))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("seed must be between");
        assertThatThrownBy(() -> initializationService.initialize(new RandomDatasetInitializationRequest(
                1, 1, 1, 1, 9_007_199_254_740_992L, LocalDate.of(2026, 1, 1))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("seed must be between");

        assertThat(customerRepository.count()).isEqualTo(customersBefore);
        assertThat(productRepository.count()).isEqualTo(productsBefore);
    }

    @Test
    void reproducesSemanticDatasetWithSameSeedAndReferenceDate() {
        RandomDatasetInitializationRequest request =
                new RandomDatasetInitializationRequest(30, 20, 25, 80, 42L, LocalDate.of(2026, 6, 6));

        initializationService.initialize(request);
        SemanticSnapshot first = snapshot();
        initializationService.initialize(request);
        SemanticSnapshot second = snapshot();

        assertThat(second).isEqualTo(first);
    }

    @Test
    void differentSeedsProduceDifferentSemanticDatasets() {
        initializationService.initialize(
                new RandomDatasetInitializationRequest(10, 10, 10, 20, 42L, LocalDate.of(2026, 6, 6)));
        SemanticSnapshot first = snapshot();
        initializationService.initialize(
                new RandomDatasetInitializationRequest(10, 10, 10, 20, 43L, LocalDate.of(2026, 6, 6)));
        SemanticSnapshot second = snapshot();

        assertThat(second).isNotEqualTo(first);
    }

    @Test
    void changingReferenceDateOnlyShiftsGeneratedDates() {
        LocalDate firstDate = LocalDate.of(2026, 6, 6);
        LocalDate secondDate = firstDate.plusDays(10);
        initializationService.initialize(new RandomDatasetInitializationRequest(10, 10, 15, 30, 42L, firstDate));
        SemanticSnapshot first = snapshot();
        initializationService.initialize(new RandomDatasetInitializationRequest(10, 10, 15, 30, 42L, secondDate));
        SemanticSnapshot second = snapshot();

        assertThat(second.withoutOrderDates()).isEqualTo(first.withoutOrderDates());
        for (int index = 0; index < first.orders().size(); index++) {
            LocalDate generatedFirstDate = first.orders().get(index).orderDate();
            LocalDate generatedSecondDate = second.orders().get(index).orderDate();
            if (generatedFirstDate == null) {
                assertThat(generatedSecondDate).isNull();
            } else {
                assertThat(generatedSecondDate).isEqualTo(generatedFirstDate.plusDays(10));
            }
        }
    }

    @Test
    void usesAndReturnsExplicitReproducibilityParameters() {
        LocalDate referenceDate = LocalDate.of(2025, 12, 31);

        RandomDatasetInitializationResult result = initializationService.initialize(
                new RandomDatasetInitializationRequest(1, 1, 1, 1, 123_456L, referenceDate));

        assertThat(result.seed()).isEqualTo(123_456L);
        assertThat(result.referenceDate()).isEqualTo(referenceDate);
    }

    @Test
    void acceptsLegacyJsonRequestWithoutReproducibilityParameters() throws Exception {
        RandomDatasetInitializationRequest request = objectMapper.readValue("""
                {
                  "customerCount": 2,
                  "productCount": 3,
                  "orderCount": 4,
                  "orderLineCount": 5
                }
                """, RandomDatasetInitializationRequest.class);

        RandomDatasetInitializationResult result = initializationService.initialize(request);

        assertThat(request.seed()).isNull();
        assertThat(request.referenceDate()).isNull();
        assertThat(result.createdCounts().total()).isEqualTo(14);
        assertThat(result.seed()).isBetween(0L, 9_007_199_254_740_991L);
        assertThat(result.referenceDate()).isNotNull();
    }

    private RandomDatasetInitializationRequest request(int customers, int products, int orders, int orderLines) {
        return new RandomDatasetInitializationRequest(customers, products, orders, orderLines, null, null);
    }

    private SemanticSnapshot snapshot() {
        List<Customer> customers = customerRepository.findAll().stream()
                .sorted(Comparator.comparing(Customer::getId))
                .toList();
        List<Product> products = productRepository.findAll().stream()
                .sorted(Comparator.comparing(Product::getId))
                .toList();
        List<CustomerOrder> orders = orderRepository.findAll().stream()
                .sorted(Comparator.comparing(CustomerOrder::getId))
                .toList();
        List<OrderLine> orderLines = orderLineRepository.findAll().stream()
                .sorted(Comparator.comparing(OrderLine::getId))
                .toList();

        Map<Long, Integer> customerPositions = positions(customers.stream().map(Customer::getId).toList());
        Map<Long, Integer> productPositions = positions(products.stream().map(Product::getId).toList());
        Map<Long, Integer> orderPositions = positions(orders.stream().map(CustomerOrder::getId).toList());

        return new SemanticSnapshot(
                customers.stream().map(customer -> new CustomerValue(customer.getName(), customer.getEmail())).toList(),
                products.stream().map(product -> new ProductValue(
                        product.getName(), product.getSku(), product.getPrice())).toList(),
                orders.stream().map(order -> new OrderValue(
                        position(customerPositions, order.getCustomer() == null ? null : order.getCustomer().getId()),
                        order.getOrderDate(),
                        order.getTotal())).toList(),
                orderLines.stream().map(line -> new OrderLineValue(
                        position(orderPositions, line.getOrder() == null ? null : line.getOrder().getId()),
                        position(productPositions, line.getProduct() == null ? null : line.getProduct().getId()),
                        line.getLineNumber(),
                        line.getQuantity(),
                        line.getUnitPrice())).toList());
    }

    private Map<Long, Integer> positions(List<Long> ids) {
        Map<Long, Integer> positions = new HashMap<>();
        for (int index = 0; index < ids.size(); index++) {
            positions.put(ids.get(index), index);
        }
        return positions;
    }

    private Integer position(Map<Long, Integer> positions, Long id) {
        return id == null ? null : positions.get(id);
    }

    private record SemanticSnapshot(
            List<CustomerValue> customers,
            List<ProductValue> products,
            List<OrderValue> orders,
            List<OrderLineValue> orderLines) {

        SemanticSnapshot withoutOrderDates() {
            return new SemanticSnapshot(
                    customers,
                    products,
                    orders.stream().map(order -> new OrderValue(order.customerPosition(), null, order.total())).toList(),
                    orderLines);
        }
    }

    private record CustomerValue(String name, String email) {
    }

    private record ProductValue(String name, String sku, BigDecimal price) {
    }

    private record OrderValue(Integer customerPosition, LocalDate orderDate, BigDecimal total) {
    }

    private record OrderLineValue(
            Integer orderPosition,
            Integer productPosition,
            int lineNumber,
            int quantity,
            BigDecimal unitPrice) {
    }
}
