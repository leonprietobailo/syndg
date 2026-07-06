package com.leonprieto.unir.tfe.dataset.demo.service;

import com.leonprieto.unir.tfe.dataset.model.domain.Customer;
import com.leonprieto.unir.tfe.dataset.model.domain.CustomerOrder;
import com.leonprieto.unir.tfe.dataset.model.domain.OrderLine;
import com.leonprieto.unir.tfe.dataset.model.domain.Product;
import com.leonprieto.unir.tfe.dataset.model.metadata.EntityMetadataService;
import com.leonprieto.unir.tfe.dataset.model.repository.CustomerOrderRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.CustomerRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.OrderLineRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.ProductRepository;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReadonlyDatasetRecordService {

    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final CustomerOrderRepository orderRepository;
    private final OrderLineRepository orderLineRepository;
    private final EntityMetadataService metadataService;

    public ReadonlyDatasetRecordService(
            CustomerRepository customerRepository,
            ProductRepository productRepository,
            CustomerOrderRepository orderRepository,
            OrderLineRepository orderLineRepository,
            EntityMetadataService metadataService) {
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.orderLineRepository = orderLineRepository;
        this.metadataService = metadataService;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> metadata() {
        return metadataService.all().stream()
                .map(item -> {
                    Map<String, Object> record = new LinkedHashMap<>();
                    record.put("entityType", item.entityType());
                    record.put("fields", item.mutableFields().stream().sorted().toList());
                    return record;
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findRecords(String entityType, String query, Integer limit) {
        int effectiveLimit = limit == null || limit <= 0 ? 20 : Math.min(limit, 100);
        String normalizedQuery = query == null ? "" : query.toLowerCase(Locale.ROOT);
        List<Map<String, Object>> records = switch (metadataService.normalize(entityType)) {
            case "Customer" -> customerRepository.findAll().stream()
                    .sorted(Comparator.comparing(Customer::getId))
                    .map(this::toMap)
                    .toList();
            case "Product" -> productRepository.findAll().stream()
                    .sorted(Comparator.comparing(Product::getId))
                    .map(this::toMap)
                    .toList();
            case "Order" -> orderRepository.findAll().stream()
                    .sorted(Comparator.comparing(CustomerOrder::getId))
                    .map(this::toMap)
                    .toList();
            case "OrderLine" -> orderLineRepository.findAll().stream()
                    .sorted(Comparator.comparing(OrderLine::getId))
                    .map(this::toMap)
                    .toList();
            default -> throw new IllegalArgumentException("Unsupported entity type: " + entityType);
        };
        return records.stream()
                .filter(record -> normalizedQuery.isBlank()
                        || record.toString().toLowerCase(Locale.ROOT).contains(normalizedQuery))
                .limit(effectiveLimit)
                .toList();
    }

    private Map<String, Object> toMap(Customer customer) {
        Map<String, Object> record = base("Customer", customer.getId(), customer.getVersion());
        record.put("name", Objects.toString(customer.getName(), ""));
        record.put("email", Objects.toString(customer.getEmail(), ""));
        return record;
    }

    private Map<String, Object> toMap(Product product) {
        Map<String, Object> record = base("Product", product.getId(), product.getVersion());
        record.put("name", Objects.toString(product.getName(), ""));
        record.put("sku", Objects.toString(product.getSku(), ""));
        record.put("price", product.getPrice());
        return record;
    }

    private Map<String, Object> toMap(CustomerOrder order) {
        Long customerId = order.getCustomer() == null ? null : order.getCustomer().getId();
        Map<String, Object> record = base("Order", order.getId(), order.getVersion());
        record.put("customerId", customerId);
        record.put("orderDate", order.getOrderDate());
        record.put("total", order.getTotal());
        record.put("lineCount", order.getLines().size());
        return record;
    }

    private Map<String, Object> toMap(OrderLine line) {
        Long orderId = line.getOrder() == null ? null : line.getOrder().getId();
        Long productId = line.getProduct() == null ? null : line.getProduct().getId();
        Map<String, Object> record = base("OrderLine", line.getId(), line.getVersion());
        record.put("orderId", orderId);
        record.put("productId", productId);
        record.put("lineNumber", line.getLineNumber());
        record.put("quantity", line.getQuantity());
        record.put("unitPrice", line.getUnitPrice());
        return record;
    }

    private Map<String, Object> base(String entityType, Long id, Long version) {
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("entityType", entityType);
        record.put("id", id);
        record.put("version", version);
        return record;
    }
}
