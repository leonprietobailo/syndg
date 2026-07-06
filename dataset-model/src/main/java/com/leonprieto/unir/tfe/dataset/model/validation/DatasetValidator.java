package com.leonprieto.unir.tfe.dataset.model.validation;

import com.leonprieto.unir.tfe.dataset.model.repository.CustomerOrderRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.CustomerRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.OrderLineRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.ProductRepository;
import com.leonprieto.unir.tfe.validation.core.ValidationContext;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import com.leonprieto.unir.tfe.validation.core.ValidationRunner;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DatasetValidator {

    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final CustomerOrderRepository orderRepository;
    private final OrderLineRepository orderLineRepository;
    private final Clock clock;

    public DatasetValidator(
            CustomerRepository customerRepository,
            ProductRepository productRepository,
            CustomerOrderRepository orderRepository,
            OrderLineRepository orderLineRepository,
            Clock clock) {
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.orderLineRepository = orderLineRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ValidationReport validateAll() {
        return run(DatasetValidationRules.all());
    }

    @Transactional(readOnly = true)
    public ValidationReport validate(String entityType, ValidationKind validationKind) {
        return run(DatasetValidationRules.rulesFor(entityType, validationKind));
    }

    private ValidationReport run(java.util.List<com.leonprieto.unir.tfe.validation.core.ValidationRule<DatasetSnapshot>> rules) {
        DatasetSnapshot snapshot = new DatasetSnapshot(
                customerRepository.findAll(),
                productRepository.findAll(),
                orderRepository.findAll(),
                orderLineRepository.findAll());
        return new ValidationRunner<DatasetSnapshot>()
                .run(rules, snapshot, new ValidationContext(clock));
    }
}
