package com.leonprieto.unir.tfe.dataset.model.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "repair_session")
public class RepairSessionEntity {

    @Id
    private String id;

    @Column(nullable = false)
    private String status;

    private Instant createdAt;

    private Instant completedAt;

    private Integer initialViolationCount;

    private Integer finalViolationCount;

    @Column(length = 4000)
    private String notes;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public Integer getInitialViolationCount() {
        return initialViolationCount;
    }

    public void setInitialViolationCount(Integer initialViolationCount) {
        this.initialViolationCount = initialViolationCount;
    }

    public Integer getFinalViolationCount() {
        return finalViolationCount;
    }

    public void setFinalViolationCount(Integer finalViolationCount) {
        this.finalViolationCount = finalViolationCount;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
