package com.leonprieto.unir.tfe.healing.orchestrator.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leonprieto.unir.tfe.healing.orchestrator.api.ScopedRepairOperationBatch;
import com.leonprieto.unir.tfe.healing.orchestrator.api.ScopedRepairResult;
import com.leonprieto.unir.tfe.healing.orchestrator.client.DatasetClient;
import com.leonprieto.unir.tfe.validation.core.Severity;
import com.leonprieto.unir.tfe.validation.core.ValidationKind;
import com.leonprieto.unir.tfe.validation.core.ValidationRepairPhase;
import com.leonprieto.unir.tfe.validation.core.ValidationSummary;
import com.leonprieto.unir.tfe.validation.core.ValidationTarget;
import com.leonprieto.unir.tfe.validation.core.ValidationWorkItem;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FakeAgentClientTest {

    @Mock
    private DatasetClient datasetClient;

    @Test
    void translatesValidationViolationIntoPolicyOperation() {
        FakeAgentClient fakeAgentClient = new FakeAgentClient(datasetClient);
        ValidationTarget target = new ValidationTarget("Customer", ValidationKind.ENTITY, "CUSTOMER_EMAIL_REQUIRED", "1", "");
        ValidationWorkItem workItem = new ValidationWorkItem(
                "violation-1",
                target,
                Severity.ERROR,
                "email",
                "",
                "Customer has no email.",
                "Set a valid email.",
                1,
                List.of("1"),
                List.of("violation-1"),
                false);
        ValidationSummary before = new ValidationSummary(
                Instant.now(),
                false,
                1,
                1,
                "fingerprint",
                Map.of(Severity.ERROR, 1L),
                Map.of("Customer", 1L),
                Map.of(ValidationKind.ENTITY, 1L));
        ValidationSummary after = new ValidationSummary(
                Instant.now(),
                true,
                0,
                0,
                "",
                Map.of(),
                Map.of(),
                Map.of());
        when(datasetClient.getRecord("Customer", 1L)).thenReturn(Map.of("version", 0));
        when(datasetClient.applyScopedOperations(any())).thenReturn(new ScopedRepairResult(true, "APPLIED",
                target, before, after, List.of(), List.of()));

        AgentResponse response = fakeAgentClient.execute(new AgentRequest(
                "session-1",
                1,
                new ValidationRepairPhase("Customer", List.of(), List.of(ValidationKind.ENTITY)),
                workItem,
                before,
                "prompt"));

        ArgumentCaptor<ScopedRepairOperationBatch> captor = ArgumentCaptor.forClass(ScopedRepairOperationBatch.class);
        verify(datasetClient).applyScopedOperations(captor.capture());
        assertThat(response.success()).isTrue();
        assertThat(captor.getValue().operations()).hasSize(1);
        assertThat(captor.getValue().target()).isEqualTo(target);
        assertThat(captor.getValue().operations().getFirst().changes())
                .containsEntry("email", "fixed-1@example.com");
    }
}
