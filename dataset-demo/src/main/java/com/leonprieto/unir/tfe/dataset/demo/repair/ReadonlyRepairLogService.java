package com.leonprieto.unir.tfe.dataset.demo.repair;

import com.leonprieto.unir.tfe.dataset.demo.api.DemoRepairLogDto;
import com.leonprieto.unir.tfe.dataset.model.audit.RepairSessionEntity;
import com.leonprieto.unir.tfe.dataset.model.repository.RepairIterationRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.RepairOperationLogRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.RepairSessionRepository;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReadonlyRepairLogService {

    private final RepairSessionRepository sessionRepository;
    private final RepairIterationRepository iterationRepository;
    private final RepairOperationLogRepository operationLogRepository;

    public ReadonlyRepairLogService(
            RepairSessionRepository sessionRepository,
            RepairIterationRepository iterationRepository,
            RepairOperationLogRepository operationLogRepository) {
        this.sessionRepository = sessionRepository;
        this.iterationRepository = iterationRepository;
        this.operationLogRepository = operationLogRepository;
    }

    @Transactional(readOnly = true)
    public DemoRepairLogDto latestLog() {
        RepairSessionEntity session = sessionRepository.findAll().stream()
                .max(Comparator
                        .comparing(RepairSessionEntity::getCreatedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(RepairSessionEntity::getId, Comparator.nullsFirst(Comparator.naturalOrder())))
                .orElse(null);
        if (session == null) {
            return DemoRepairLogDto.empty();
        }
        return toDto(session);
    }

    private DemoRepairLogDto toDto(RepairSessionEntity session) {
        List<DemoRepairLogDto.DemoIterationLogDto> iterations = iterationRepository
                .findBySessionIdOrderByIterationNumberAscIdAsc(session.getId())
                .stream()
                .map(iteration -> new DemoRepairLogDto.DemoIterationLogDto(
                        iteration.getId(),
                        iteration.getIterationNumber(),
                        iteration.getStatus(),
                        iteration.getPromptSummary(),
                        iteration.getBeforeReport(),
                        iteration.getAfterReport()))
                .toList();
        List<DemoRepairLogDto.DemoOperationLogDto> operations = operationLogRepository
                .findBySessionIdOrderByIterationNumberAscIdAsc(session.getId())
                .stream()
                .map(operation -> new DemoRepairLogDto.DemoOperationLogDto(
                        operation.getId(),
                        operation.getIterationNumber(),
                        operation.getOperationType(),
                        operation.getEntityType(),
                        operation.getEntityId(),
                        operation.getStatus(),
                        operation.getReason(),
                        operation.getBeforeSnapshot(),
                        operation.getAfterSnapshot(),
                        operation.getErrorMessage()))
                .toList();
        return new DemoRepairLogDto(toSessionDto(session), iterations, operations);
    }

    private DemoRepairLogDto.DemoRepairSessionDto toSessionDto(RepairSessionEntity session) {
        Instant createdAt = session.getCreatedAt();
        Instant completedAt = session.getCompletedAt();
        return new DemoRepairLogDto.DemoRepairSessionDto(
                session.getId(),
                session.getStatus(),
                createdAt,
                completedAt,
                session.getInitialViolationCount(),
                session.getFinalViolationCount(),
                session.getNotes());
    }
}
