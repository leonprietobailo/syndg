package com.leonprieto.unir.tfe.healing.orchestrator.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.leonprieto.unir.tfe.healing.orchestrator.api.HealingRunRequest;
import com.leonprieto.unir.tfe.healing.orchestrator.api.HealingRunStatusDto;
import com.leonprieto.unir.tfe.healing.orchestrator.service.HealingOrchestratorService;
import com.leonprieto.unir.tfe.healing.orchestrator.service.HealingRunManager;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class HealingControllerTest {

    @Mock
    private HealingOrchestratorService orchestratorService;

    @Mock
    private HealingRunManager runManager;

    @Test
    void startsAsyncRunWithAcceptedStatus() {
        HealingController controller = new HealingController(orchestratorService, runManager);
        HealingRunRequest request = new HealingRunRequest("notes");
        HealingRunStatusDto status = new HealingRunStatusDto(
                "run-1", "RUNNING", null, Instant.now(), null, 0, 0,
                null, null, null, null, List.of(), null);
        when(runManager.start(request)).thenReturn(status);

        ResponseEntity<HealingRunStatusDto> response = controller.start(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isSameAs(status);
    }

    @Test
    void returnsNoContentWhenNoCurrentRunExists() {
        HealingController controller = new HealingController(orchestratorService, runManager);
        when(runManager.current()).thenReturn(null);

        ResponseEntity<HealingRunStatusDto> response = controller.current();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }
}
