package com.leonprieto.unir.tfe.dataset.service.initialization;

import com.leonprieto.unir.tfe.dataset.model.domain.Customer;
import com.leonprieto.unir.tfe.dataset.model.domain.CustomerOrder;
import com.leonprieto.unir.tfe.dataset.model.domain.OrderLine;
import com.leonprieto.unir.tfe.dataset.model.domain.Product;
import com.leonprieto.unir.tfe.dataset.model.repository.CustomerOrderRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.CustomerRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.OrderLineRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.ProductRepository;
import com.leonprieto.unir.tfe.dataset.service.api.DatasetInitializationCounts;
import com.leonprieto.unir.tfe.dataset.service.api.RandomDatasetInitializationRequest;
import com.leonprieto.unir.tfe.dataset.service.api.RandomDatasetInitializationResult;
import com.leonprieto.unir.tfe.dataset.service.validation.ValidationFacade;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import jakarta.persistence.Column;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Version;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Function;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RandomDatasetInitializationService {

    private static final int BATCH_SIZE = 500;
    private static final int NULL_PERCENT = 20;
    private static final int MAX_CUSTOMERS = 10_000;
    private static final int MAX_PRODUCTS = 10_000;
    private static final int MAX_ORDERS = 10_000;
    private static final int MAX_ORDER_LINES = 50_000;
    private static final int MAX_TOTAL_RECORDS = 80_000;
    private static final long MAX_SAFE_JAVASCRIPT_INTEGER = 9_007_199_254_740_991L;
    private static final SecureRandom SEED_GENERATOR = new SecureRandom();
    private static final char[] ALPHANUMERIC =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789".toCharArray();

    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final CustomerOrderRepository orderRepository;
    private final OrderLineRepository orderLineRepository;
    private final ValidationFacade validationFacade;
    private final EntityManager entityManager;
    private final Clock clock;

    public RandomDatasetInitializationService(
            CustomerRepository customerRepository,
            ProductRepository productRepository,
            CustomerOrderRepository orderRepository,
            OrderLineRepository orderLineRepository,
            ValidationFacade validationFacade,
            EntityManager entityManager,
            Clock clock) {
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.orderLineRepository = orderLineRepository;
        this.validationFacade = validationFacade;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    @Transactional
    public RandomDatasetInitializationResult initialize(RandomDatasetInitializationRequest request) {
        DatasetInitializationCounts requestedCounts = validateCounts(request);
        long seed = effectiveSeed(request.seed());
        LocalDate referenceDate = request.referenceDate() == null ? LocalDate.now(clock) : request.referenceDate();
        Random random = new Random(seed);
        List<String> warnings = new ArrayList<>();

        resetDataset();

        List<Long> customerIds = createCustomers(requestedCounts.customerCount(), random, referenceDate);
        List<Long> productIds = createProducts(requestedCounts.productCount(), random, referenceDate);
        List<Long> orderIds = createOrders(
                requestedCounts.orderCount(), customerIds, warnings, random, referenceDate);
        int orderLinesCreated = createOrderLines(
                requestedCounts.orderLineCount(), orderIds, productIds, warnings, random, referenceDate);

        entityManager.flush();
        entityManager.clear();
        ValidationSummary validationSummary = validationFacade.summary();
        DatasetInitializationCounts createdCounts = new DatasetInitializationCounts(
                customerIds.size(),
                productIds.size(),
                orderIds.size(),
                orderLinesCreated);
        return new RandomDatasetInitializationResult(
                requestedCounts, createdCounts, seed, referenceDate, warnings, validationSummary);
    }

    private DatasetInitializationCounts validateCounts(RandomDatasetInitializationRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("initialization request must not be null");
        }
        DatasetInitializationCounts counts = new DatasetInitializationCounts(
                count("customerCount", request.customerCount(), MAX_CUSTOMERS),
                count("productCount", request.productCount(), MAX_PRODUCTS),
                count("orderCount", request.orderCount(), MAX_ORDERS),
                count("orderLineCount", request.orderLineCount(), MAX_ORDER_LINES));
        if (counts.total() > MAX_TOTAL_RECORDS) {
            throw new IllegalArgumentException("Total generated records must be <= " + MAX_TOTAL_RECORDS);
        }
        return counts;
    }

    private long effectiveSeed(Long seed) {
        if (seed == null) {
            return SEED_GENERATOR.nextLong(MAX_SAFE_JAVASCRIPT_INTEGER + 1);
        }
        if (seed < 0 || seed > MAX_SAFE_JAVASCRIPT_INTEGER) {
            throw new IllegalArgumentException(
                    "seed must be between 0 and " + MAX_SAFE_JAVASCRIPT_INTEGER);
        }
        return seed;
    }

    private int count(String fieldName, Integer value, int max) {
        int effectiveValue = value == null ? 0 : value;
        if (effectiveValue < 0) {
            throw new IllegalArgumentException(fieldName + " must be >= 0");
        }
        if (effectiveValue > max) {
            throw new IllegalArgumentException(fieldName + " must be <= " + max);
        }
        return effectiveValue;
    }

    private void resetDataset() {
        orderLineRepository.deleteAllInBatch();
        orderRepository.deleteAllInBatch();
        productRepository.deleteAllInBatch();
        customerRepository.deleteAllInBatch();
        entityManager.flush();
        entityManager.clear();
    }

    private List<Long> createCustomers(int count, Random random, LocalDate referenceDate) {
        List<Long> ids = new ArrayList<>(count);
        List<Customer> batch = new ArrayList<>(BATCH_SIZE);
        for (int index = 0; index < count; index++) {
            Customer customer = new Customer();
            customer.setName((String) randomScalarValue(Customer.class, "name", random, referenceDate));
            customer.setEmail((String) randomScalarValue(Customer.class, "email", random, referenceDate));
            batch.add(customer);
            flushBatchIfFull(batch, customerRepository, ids, Customer::getId);
        }
        flushBatch(batch, customerRepository, ids, Customer::getId);
        return ids;
    }

    private List<Long> createProducts(int count, Random random, LocalDate referenceDate) {
        List<Long> ids = new ArrayList<>(count);
        List<Product> batch = new ArrayList<>(BATCH_SIZE);
        for (int index = 0; index < count; index++) {
            Product product = new Product();
            product.setName((String) randomScalarValue(Product.class, "name", random, referenceDate));
            product.setSku((String) randomScalarValue(Product.class, "sku", random, referenceDate));
            product.setPrice((BigDecimal) randomScalarValue(Product.class, "price", random, referenceDate));
            batch.add(product);
            flushBatchIfFull(batch, productRepository, ids, Product::getId);
        }
        flushBatch(batch, productRepository, ids, Product::getId);
        return ids;
    }

    private List<Long> createOrders(
            int count,
            List<Long> customerIds,
            List<String> warnings,
            Random random,
            LocalDate referenceDate) {
        List<Long> ids = new ArrayList<>(count);
        List<CustomerOrder> batch = new ArrayList<>(BATCH_SIZE);
        for (int index = 0; index < count; index++) {
            CustomerOrder order = new CustomerOrder();
            order.setCustomer(randomReference(
                    CustomerOrder.class, "customer", Customer.class, customerIds, warnings, random));
            order.setOrderDate((LocalDate) randomScalarValue(
                    CustomerOrder.class, "orderDate", random, referenceDate));
            order.setTotal((BigDecimal) randomScalarValue(
                    CustomerOrder.class, "total", random, referenceDate));
            batch.add(order);
            flushBatchIfFull(batch, orderRepository, ids, CustomerOrder::getId);
        }
        flushBatch(batch, orderRepository, ids, CustomerOrder::getId);
        return ids;
    }

    private int createOrderLines(
            int count,
            List<Long> orderIds,
            List<Long> productIds,
            List<String> warnings,
            Random random,
            LocalDate referenceDate) {
        if (orderIds.isEmpty()) {
            if (count > 0) {
                addWarning(warnings, "No OrderLine records were generated because no Order records were generated.");
            }
            return 0;
        }
        int created = 0;
        List<OrderLine> batch = new ArrayList<>(BATCH_SIZE);
        for (int index = 0; index < count; index++) {
            OrderLine line = new OrderLine();
            line.setOrder(randomReference(
                    OrderLine.class, "order", CustomerOrder.class, orderIds, warnings, random));
            line.setProduct(randomReference(
                    OrderLine.class, "product", Product.class, productIds, warnings, random));
            line.setLineNumber((Integer) randomScalarValue(
                    OrderLine.class, "lineNumber", random, referenceDate));
            line.setQuantity((Integer) randomScalarValue(
                    OrderLine.class, "quantity", random, referenceDate));
            line.setUnitPrice((BigDecimal) randomScalarValue(
                    OrderLine.class, "unitPrice", random, referenceDate));
            batch.add(line);
            created += flushBatchIfFull(batch, orderLineRepository);
        }
        created += flushBatch(batch, orderLineRepository);
        return created;
    }

    private <T> void flushBatchIfFull(
            List<T> batch,
            JpaRepository<T, Long> repository,
            List<Long> ids,
            Function<T, Long> idExtractor) {
        if (batch.size() >= BATCH_SIZE) {
            flushBatch(batch, repository, ids, idExtractor);
        }
    }

    private <T> void flushBatch(
            List<T> batch,
            JpaRepository<T, Long> repository,
            List<Long> ids,
            Function<T, Long> idExtractor) {
        if (batch.isEmpty()) {
            return;
        }
        repository.saveAll(batch);
        repository.flush();
        batch.stream().map(idExtractor).forEach(ids::add);
        entityManager.clear();
        batch.clear();
    }

    private <T> int flushBatchIfFull(List<T> batch, JpaRepository<T, Long> repository) {
        return batch.size() >= BATCH_SIZE ? flushBatch(batch, repository) : 0;
    }

    private <T> int flushBatch(List<T> batch, JpaRepository<T, Long> repository) {
        if (batch.isEmpty()) {
            return 0;
        }
        int size = batch.size();
        repository.saveAll(batch);
        repository.flush();
        entityManager.clear();
        batch.clear();
        return size;
    }

    private <T> T randomReference(
            Class<?> ownerType,
            String fieldName,
            Class<T> targetType,
            List<Long> targetIds,
            List<String> warnings,
            Random random) {
        Field field = field(ownerType, fieldName);
        if (targetIds.isEmpty()) {
            addWarning(warnings, ownerType.getSimpleName() + "." + fieldName
                    + " was left null because no " + targetType.getSimpleName() + " records were generated.");
            return null;
        }
        if (isNullable(field) && nullChance(random)) {
            return null;
        }
        Long targetId = targetIds.get(random.nextInt(targetIds.size()));
        return entityManager.getReference(targetType, targetId);
    }

    private Object randomScalarValue(
            Class<?> entityType,
            String fieldName,
            Random random,
            LocalDate referenceDate) {
        Field field = field(entityType, fieldName);
        if (field.isAnnotationPresent(Id.class)
                || field.isAnnotationPresent(Version.class)
                || field.isAnnotationPresent(OneToMany.class)) {
            throw new IllegalArgumentException("Field " + entityType.getSimpleName() + "." + fieldName
                    + " is not eligible for random scalar generation");
        }
        if (isNullable(field) && nullChance(random)) {
            return null;
        }
        Class<?> type = field.getType();
        if (type == String.class) {
            return randomAlphanumeric(random);
        }
        if (type == int.class || type == Integer.class) {
            return random.nextInt(-25, 101);
        }
        if (type == long.class || type == Long.class) {
            return random.nextLong(-1_000L, 1_001L);
        }
        if (type == boolean.class || type == Boolean.class) {
            return random.nextBoolean();
        }
        if (type == BigDecimal.class) {
            return BigDecimal.valueOf(random.nextLong(-100_000L, 100_001L), 2);
        }
        if (type == LocalDate.class) {
            return referenceDate.plusDays(random.nextInt(-365, 31));
        }
        throw new IllegalArgumentException("Unsupported random datatype for " + entityType.getSimpleName()
                + "." + fieldName + ": " + type.getSimpleName());
    }

    private boolean isNullable(Field field) {
        if (field.getType().isPrimitive()) {
            return false;
        }
        Column column = field.getAnnotation(Column.class);
        if (column != null && !column.nullable()) {
            return false;
        }
        ManyToOne manyToOne = field.getAnnotation(ManyToOne.class);
        return manyToOne == null || manyToOne.optional();
    }

    private Field field(Class<?> ownerType, String fieldName) {
        try {
            return ownerType.getDeclaredField(fieldName);
        } catch (NoSuchFieldException ex) {
            throw new IllegalArgumentException("Unknown field " + ownerType.getSimpleName() + "." + fieldName, ex);
        }
    }

    private String randomAlphanumeric(Random random) {
        int length = random.nextInt(8, 25);
        StringBuilder builder = new StringBuilder(length);
        for (int index = 0; index < length; index++) {
            builder.append(ALPHANUMERIC[random.nextInt(ALPHANUMERIC.length)]);
        }
        return builder.toString();
    }

    private boolean nullChance(Random random) {
        return random.nextInt(100) < NULL_PERCENT;
    }

    private void addWarning(List<String> warnings, String warning) {
        if (!warnings.contains(warning)) {
            warnings.add(warning);
        }
    }
}
