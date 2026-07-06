package com.leonprieto.unir.tfe.dataset.model.repository;

import com.leonprieto.unir.tfe.dataset.model.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
}
