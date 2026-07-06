package com.leonprieto.unir.tfe.dataset.model.repository;

import com.leonprieto.unir.tfe.dataset.model.domain.CustomerOrder;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    @Override
    @EntityGraph(attributePaths = {"customer", "lines", "lines.product"})
    List<CustomerOrder> findAll();
}
