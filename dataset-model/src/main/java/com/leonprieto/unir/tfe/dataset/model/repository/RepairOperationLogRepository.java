package com.leonprieto.unir.tfe.dataset.model.repository;

import com.leonprieto.unir.tfe.dataset.model.audit.RepairOperationLogEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RepairOperationLogRepository extends JpaRepository<RepairOperationLogEntity, Long> {

    List<RepairOperationLogEntity> findBySessionIdOrderByIterationNumberAscIdAsc(String sessionId);
}
