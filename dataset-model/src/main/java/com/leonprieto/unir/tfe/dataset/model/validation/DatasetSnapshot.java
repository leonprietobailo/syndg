package com.leonprieto.unir.tfe.dataset.model.validation;

import com.leonprieto.unir.tfe.dataset.model.domain.Customer;
import com.leonprieto.unir.tfe.dataset.model.domain.CustomerOrder;
import com.leonprieto.unir.tfe.dataset.model.domain.OrderLine;
import com.leonprieto.unir.tfe.dataset.model.domain.Product;
import java.util.List;

public record DatasetSnapshot(
        List<Customer> customers,
        List<Product> products,
        List<CustomerOrder> orders,
        List<OrderLine> orderLines) {

    public DatasetSnapshot {
        customers = List.copyOf(customers == null ? List.of() : customers);
        products = List.copyOf(products == null ? List.of() : products);
        orders = List.copyOf(orders == null ? List.of() : orders);
        orderLines = List.copyOf(orderLines == null ? List.of() : orderLines);
    }
}
