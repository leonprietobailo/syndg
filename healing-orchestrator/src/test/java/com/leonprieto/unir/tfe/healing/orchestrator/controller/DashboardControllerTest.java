package com.leonprieto.unir.tfe.healing.orchestrator.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leonprieto.unir.tfe.healing.orchestrator.api.DatasetInitializationCounts;
import com.leonprieto.unir.tfe.healing.orchestrator.api.RandomDatasetInitializationRequest;
import com.leonprieto.unir.tfe.healing.orchestrator.api.RandomDatasetInitializationResult;
import com.leonprieto.unir.tfe.healing.orchestrator.client.DatasetClient;
import com.leonprieto.unir.tfe.healing.orchestrator.service.HealingRunAlreadyRunningException;
import com.leonprieto.unir.tfe.healing.orchestrator.service.HealingRunManager;
import com.leonprieto.unir.tfe.validation.core.ValidationReport;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DashboardControllerTest {

    @Mock
    private DatasetClient datasetClient;

    @Mock
    private HealingRunManager runManager;

    @Test
    void proxiesDatasetAndValidationRequestsToDatasetService() {
        DashboardController controller = new DashboardController(datasetClient, runManager);
        ValidationSummary summary = new ValidationSummary(
                Instant.now(), true, 0, 0, "", Map.of(), Map.of(), Map.of());
        ValidationReport report = ValidationReport.empty();
        when(datasetClient.getDatasetMetadata()).thenReturn(List.of(Map.of("entityType", "Customer")));
        when(datasetClient.findRecords("Customer", "alice", 25))
                .thenReturn(List.of(Map.of("entityType", "Customer", "id", 1)));
        when(datasetClient.getValidationSummary()).thenReturn(summary);
        when(datasetClient.getValidationReport()).thenReturn(report);
        when(datasetClient.getRepairLog("session-1")).thenReturn(Map.of("operations", List.of()));

        assertThat(controller.metadata()).hasSize(1);
        assertThat(controller.records("Customer", "alice", 25)).hasSize(1);
        assertThat(controller.summary()).isSameAs(summary);
        assertThat(controller.report()).isSameAs(report);
        assertThat(controller.repairLog("session-1")).containsKey("operations");
        verify(datasetClient).findRecords("Customer", "alice", 25);
    }

    @Test
    void proxiesRandomInitializationAndClearsCompletedRunState() {
        DashboardController controller = new DashboardController(datasetClient, runManager);
        RandomDatasetInitializationRequest request =
                new RandomDatasetInitializationRequest(1, 2, 3, 4, 42L, LocalDate.of(2026, 6, 6));
        RandomDatasetInitializationResult result = new RandomDatasetInitializationResult(
                new DatasetInitializationCounts(1, 2, 3, 4),
                new DatasetInitializationCounts(1, 2, 3, 4),
                42L,
                LocalDate.of(2026, 6, 6),
                List.of(),
                new ValidationSummary(Instant.now(), true, 0, 0, "", Map.of(), Map.of(), Map.of()));
        when(runManager.isCurrentRunRunning()).thenReturn(false);
        when(datasetClient.initializeRandomDataset(request)).thenReturn(result);

        assertThat(controller.initializeRandomDataset(request)).isSameAs(result);

        verify(datasetClient).initializeRandomDataset(request);
        verify(runManager).clearCurrentIfNotRunning();
    }

    @Test
    void rejectsRandomInitializationWhileHealingRunIsRunning() {
        DashboardController controller = new DashboardController(datasetClient, runManager);
        RandomDatasetInitializationRequest request =
                new RandomDatasetInitializationRequest(1, 1, 1, 1, null, null);
        when(runManager.isCurrentRunRunning()).thenReturn(true);

        assertThatThrownBy(() -> controller.initializeRandomDataset(request))
                .isInstanceOf(HealingRunAlreadyRunningException.class)
                .hasMessageContaining("Cannot initialize dataset");
    }
}
