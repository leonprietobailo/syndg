package com.leonprieto.unir.tfe.dataset.service.bootstrap;

import com.leonprieto.unir.tfe.dataset.model.domain.Customer;
import com.leonprieto.unir.tfe.dataset.model.domain.CustomerOrder;
import com.leonprieto.unir.tfe.dataset.model.domain.OrderLine;
import com.leonprieto.unir.tfe.dataset.model.domain.Product;
import com.leonprieto.unir.tfe.dataset.model.repository.CustomerOrderRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.CustomerRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.ProductRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "dataset.seed-invalid-demo-data", havingValue = "true", matchIfMissing = true)
public class DemoDataSeeder implements CommandLineRunner {

    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final CustomerOrderRepository orderRepository;
    private final Clock clock;

    public DemoDataSeeder(
            CustomerRepository customerRepository,
            ProductRepository productRepository,
            CustomerOrderRepository orderRepository,
            Clock clock) {
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.clock = clock;
    }

    @Override
    public void run(String... args) {
        if (customerRepository.count() > 0 || productRepository.count() > 0 || orderRepository.count() > 0) {
            return;
        }

        Customer alice = new Customer();
        alice.setName("Alice Example");
        alice.setEmail("");
        customerRepository.save(alice);

        Customer bob = new Customer();
        bob.setName("Bob Example");
        bob.setEmail("bob-at-example");
        customerRepository.save(bob);

        Product productA = new Product();
        productA.setName("Notebook");
        productA.setSku("DUP-001");
        productA.setPrice(new BigDecimal("12.50"));
        productRepository.save(productA);

        Product productB = new Product();
        productB.setName("Pen");
        productB.setSku("DUP-001");
        productB.setPrice(new BigDecimal("1.20"));
        productRepository.save(productB);

        Product productC = new Product();
        productC.setName("Broken product");
        productC.setSku("");
        productC.setPrice(new BigDecimal("-3.00"));
        productRepository.save(productC);

        CustomerOrder badlySequencedOrder = new CustomerOrder();
        badlySequencedOrder.setCustomer(alice);
        badlySequencedOrder.setOrderDate(LocalDate.now(clock).plusDays(2));
        badlySequencedOrder.setTotal(new BigDecimal("31.00"));
        addLine(badlySequencedOrder, productA, 1, 1, productA.getPrice());
        addLine(badlySequencedOrder, productB, 1, 2, productB.getPrice());
        addLine(badlySequencedOrder, productA, 3, 1, productA.getPrice());
        addLine(badlySequencedOrder, productB, 0, 3, productB.getPrice());
        addLine(badlySequencedOrder, productA, 7, 0, productA.getPrice());
        orderRepository.save(badlySequencedOrder);

        CustomerOrder duplicateOnlyOrder = new CustomerOrder();
        duplicateOnlyOrder.setCustomer(alice);
        duplicateOnlyOrder.setOrderDate(LocalDate.now(clock).minusDays(1));
        duplicateOnlyOrder.setTotal(new BigDecimal("58.40"));
        addLine(duplicateOnlyOrder, productA, 1, 1, productA.getPrice());
        addLine(duplicateOnlyOrder, productB, 1, 4, productB.getPrice());
        addLine(duplicateOnlyOrder, productA, 1, 2, productA.getPrice());
        addLine(duplicateOnlyOrder, productB, 1, 3, productB.getPrice());
        addLine(duplicateOnlyOrder, productA, 1, 1, productA.getPrice());
        orderRepository.save(duplicateOnlyOrder);

        CustomerOrder highNumberOrder = new CustomerOrder();
        highNumberOrder.setCustomer(alice);
        highNumberOrder.setOrderDate(LocalDate.now(clock).minusDays(2));
        highNumberOrder.setTotal(new BigDecimal("91.10"));
        addLine(highNumberOrder, productA, 1, 2, productA.getPrice());
        addLine(highNumberOrder, productB, 2, 1, productB.getPrice());
        addLine(highNumberOrder, productA, 99, 5, productA.getPrice());
        addLine(highNumberOrder, productB, -2, 2, productB.getPrice());
        orderRepository.save(highNumberOrder);

        CustomerOrder validOrder = new CustomerOrder();
        validOrder.setCustomer(alice);
        validOrder.setOrderDate(LocalDate.now(clock).minusDays(3));
        validOrder.setTotal(new BigDecimal("82.20"));
        addLine(validOrder, productA, 1, 1, productA.getPrice());
        addLine(validOrder, productB, 2, 2, productB.getPrice());
        addLine(validOrder, productA, 3, 3, productA.getPrice());
        addLine(validOrder, productB, 4, 4, productB.getPrice());
        addLine(validOrder, productA, 5, 2, productA.getPrice());
        orderRepository.save(validOrder);
    }

    private void addLine(CustomerOrder order, Product product, int lineNumber, int quantity, BigDecimal unitPrice) {
        OrderLine line = new OrderLine();
        line.setProduct(product);
        line.setLineNumber(lineNumber);
        line.setQuantity(quantity);
        line.setUnitPrice(unitPrice);
        order.addLine(line);
    }
}
