package com.leonprieto.unir.tfe.dataset.service.repair;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leonprieto.unir.tfe.dataset.model.audit.RepairIterationEntity;
import com.leonprieto.unir.tfe.dataset.model.audit.RepairOperationLogEntity;
import com.leonprieto.unir.tfe.dataset.model.audit.RepairSessionEntity;
import com.leonprieto.unir.tfe.dataset.model.repository.RepairIterationRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.RepairOperationLogRepository;
import com.leonprieto.unir.tfe.dataset.model.repository.RepairSessionRepository;
import com.leonprieto.unir.tfe.dataset.service.api.IterationAuditRequest;
import com.leonprieto.unir.tfe.dataset.service.api.OperationResult;
import com.leonprieto.unir.tfe.dataset.service.api.RepairLogDto;
import com.leonprieto.unir.tfe.dataset.service.api.RepairOperationBatch;
import com.leonprieto.unir.tfe.dataset.service.api.RepairResult;
import com.leonprieto.unir.tfe.dataset.service.api.RepairSessionDto;
import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RepairAuditService {

    private final RepairSessionRepository sessionRepository;
    private final RepairIterationRepository iterationRepository;
    private final RepairOperationLogRepository operationLogRepository;
    private final ObjectMapper objectMapper;

    public RepairAuditService(
            RepairSessionRepository sessionRepository,
            RepairIterationRepository iterationRepository,
            RepairOperationLogRepository operationLogRepository,
            ObjectMapper objectMapper) {
        this.sessionRepository = sessionRepository;
        this.iterationRepository = iterationRepository;
        this.operationLogRepository = operationLogRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public RepairSessionDto createSession(ValidationReport initialReport, String notes) {
        RepairSessionEntity entity = new RepairSessionEntity();
        entity.setId(UUID.randomUUID().toString());
        entity.setStatus("RUNNING");
        entity.setCreatedAt(Instant.now());
        entity.setInitialViolationCount(initialReport == null ? null : initialReport.totalViolations());
        entity.setNotes(notes);
        return toDto(sessionRepository.save(entity));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public RepairSessionDto completeSession(String sessionId, String status, Integer finalViolationCount) {
        RepairSessionEntity entity = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Repair session not found: " + sessionId));
        entity.setStatus(status == null || status.isBlank() ? "COMPLETED" : status);
        entity.setFinalViolationCount(finalViolationCount);
        entity.setCompletedAt(Instant.now());
        return toDto(sessionRepository.save(entity));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordIteration(IterationAuditRequest request) {
        RepairIterationEntity entity = new RepairIterationEntity();
        entity.setSessionId(request.sessionId());
        entity.setIterationNumber(request.iterationNumber());
        entity.setStatus(request.status());
        entity.setPromptSummary("""
                entityType=%s validationKind=%s workItemId=%s

                %s
                """.formatted(request.entityType(), request.validationKind(), request.workItemId(), request.promptSummary()));
        entity.setBeforeReport(toJson(request.beforeSummary()));
        entity.setAfterReport(toJson(request.afterSummary()));
        entity.setCreatedAt(Instant.now());
        iterationRepository.save(entity);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordOperationResults(RepairOperationBatch batch, RepairResult result) {
        for (OperationResult operationResult : result.operations()) {
            RepairOperationLogEntity entity = new RepairOperationLogEntity();
            entity.setSessionId(batch.sessionId());
            entity.setIterationNumber(batch.iterationNumber());
            entity.setOperationType(operationResult.operation() == null ? null : operationResult.operation().operationType());
            entity.setEntityType(operationResult.operation() == null ? null : operationResult.operation().entityType());
            entity.setEntityId(operationResult.operation() == null || operationResult.operation().entityId() == null
                    ? null : String.valueOf(operationResult.operation().entityId()));
            entity.setStatus(operationResult.status());
            entity.setReason(operationResult.operation() == null ? null : operationResult.operation().reason());
            entity.setBeforeSnapshot(toJson(operationResult.beforeSnapshot()));
            entity.setAfterSnapshot(toJson(operationResult.afterSnapshot()));
            entity.setErrorMessage(operationResult.errorMessage());
            entity.setCreatedAt(Instant.now());
            operationLogRepository.save(entity);
        }
    }

    @Transactional(readOnly = true)
    public RepairLogDto getLog(String sessionId) {
        RepairSessionDto session = sessionRepository.findById(sessionId)
                .map(this::toDto)
                .orElseThrow(() -> new IllegalArgumentException("Repair session not found: " + sessionId));
        List<RepairLogDto.IterationLogDto> iterations = iterationRepository
                .findBySessionIdOrderByIterationNumberAscIdAsc(sessionId)
                .stream()
                .map(iteration -> new RepairLogDto.IterationLogDto(
                        iteration.getId(),
                        iteration.getIterationNumber(),
                        iteration.getStatus(),
                        iteration.getPromptSummary(),
                        iteration.getBeforeReport(),
                        iteration.getAfterReport()))
                .toList();
        List<RepairLogDto.OperationLogDto> operations = operationLogRepository
                .findBySessionIdOrderByIterationNumberAscIdAsc(sessionId)
                .stream()
                .map(operation -> new RepairLogDto.OperationLogDto(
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
        return new RepairLogDto(session, iterations, operations);
    }

    private RepairSessionDto toDto(RepairSessionEntity entity) {
        return new RepairSessionDto(
                entity.getId(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getCompletedAt(),
                entity.getInitialViolationCount(),
                entity.getFinalViolationCount(),
                entity.getNotes());
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize audit payload", ex);
        }
    }
}
