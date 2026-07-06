package com.leonprieto.unir.tfe.dataset.model.metadata;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class EntityMetadataService {

    private final Map<String, EntityMetadata> metadata = Map.of(
            "Customer", new EntityMetadata("Customer", Set.of("name", "email"), Set.of("UPDATE_FIELD", "CREATE_RECORD")),
            "Product", new EntityMetadata("Product", Set.of("name", "sku", "price"), Set.of("UPDATE_FIELD", "CREATE_RECORD")),
            "Order", new EntityMetadata("Order", Set.of("customerId", "orderDate", "total"), Set.of("UPDATE_FIELD")),
            "OrderLine", new EntityMetadata("OrderLine", Set.of("productId", "lineNumber", "quantity", "unitPrice"), Set.of("UPDATE_FIELD")));

    public List<EntityMetadata> all() {
        return metadata.values().stream()
                .sorted(Comparator.comparing(EntityMetadata::entityType))
                .toList();
    }

    public EntityMetadata get(String entityType) {
        EntityMetadata found = metadata.get(normalize(entityType));
        if (found == null) {
            throw new IllegalArgumentException("Unsupported entity type: " + entityType);
        }
        return found;
    }

    public String normalize(String entityType) {
        if (entityType == null || entityType.isBlank()) {
            throw new IllegalArgumentException("entityType must not be blank");
        }
        return metadata.keySet().stream()
                .filter(key -> key.equalsIgnoreCase(entityType.trim()))
                .findFirst()
                .orElse(entityType.trim());
    }

    public record EntityMetadata(String entityType, Set<String> mutableFields, Set<String> allowedOperations) {
    }
}
