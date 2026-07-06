package com.leonprieto.unir.tfe.dataset.model.repository;

import com.leonprieto.unir.tfe.dataset.model.domain.OrderLine;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderLineRepository extends JpaRepository<OrderLine, Long> {

    @Override
    @EntityGraph(attributePaths = {"order", "product"})
    List<OrderLine> findAll();
}
