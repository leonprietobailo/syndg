package com.leonprieto.unir.tfe.dataset.model.repository;

import com.leonprieto.unir.tfe.dataset.model.audit.RepairSessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RepairSessionRepository extends JpaRepository<RepairSessionEntity, String> {
}
