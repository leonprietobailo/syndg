package com.leonprieto.unir.tfe.dataset.model.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "repair_iteration")
public class RepairIterationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String sessionId;

    private Integer iterationNumber;

    private String status;

    @Lob
    @Column(length = 100000)
    private String promptSummary;

    @Lob
    @Column(length = 100000)
    private String beforeReport;

    @Lob
    @Column(length = 100000)
    private String afterReport;

    private Instant createdAt;

    public Long getId() {
        return id;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public Integer getIterationNumber() {
        return iterationNumber;
    }

    public void setIterationNumber(Integer iterationNumber) {
        this.iterationNumber = iterationNumber;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPromptSummary() {
        return promptSummary;
    }

    public void setPromptSummary(String promptSummary) {
        this.promptSummary = promptSummary;
    }

    public String getBeforeReport() {
        return beforeReport;
    }

    public void setBeforeReport(String beforeReport) {
        this.beforeReport = beforeReport;
    }

    public String getAfterReport() {
        return afterReport;
    }

    public void setAfterReport(String afterReport) {
        this.afterReport = afterReport;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
