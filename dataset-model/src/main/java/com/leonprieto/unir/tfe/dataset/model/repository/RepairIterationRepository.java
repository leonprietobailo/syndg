package com.leonprieto.unir.tfe.dataset.model.repository;

import com.leonprieto.unir.tfe.dataset.model.audit.RepairIterationEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RepairIterationRepository extends JpaRepository<RepairIterationEntity, Long> {

    List<RepairIterationEntity> findBySessionIdOrderByIterationNumberAscIdAsc(String sessionId);
}
