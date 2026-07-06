package com.leonprieto.unir.tfe.healing.orchestrator.prompt;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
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

class HealingPromptFactoryTest {

    @Test
    void instructsAgentToRepairOneOperationAtATime() {
        HealingPromptFactory factory = new HealingPromptFactory(new ObjectMapper().findAndRegisterModules());
        ValidationRepairPhase phase = new ValidationRepairPhase("Customer", List.of(), List.of(ValidationKind.ENTITY));
        ValidationWorkItem workItem = new ValidationWorkItem(
                "violation-1",
                new ValidationTarget("Customer", ValidationKind.ENTITY, "CUSTOMER_EMAIL_REQUIRED", "1", ""),
                Severity.ERROR,
                "email",
                "",
                "Customer has no email.",
                "Set a valid email.",
                1,
                List.of("1"),
                List.of("violation-1"),
                false);
        ValidationSummary summary = new ValidationSummary(
                Instant.now(),
                false,
                1,
                1,
                "fingerprint",
                Map.of(Severity.ERROR, 1L),
                Map.of("Customer", 1L),
                Map.of(ValidationKind.ENTITY, 1L));

        String prompt = factory.buildPrompt("session-1", 1, phase, workItem, summary);

        assertThat(prompt)
                .contains("Repair only the current validation work item.")
                .contains("Do not call MCP tools in parallel")
                .contains("operations array containing exactly one operation")
                .contains("dataset_apply_scoped_operations")
                .contains("After dataset_apply_scoped_operations returns, do not call any more tools")
                .contains("Do not call repair_get_session_log during normal repair")
                .contains("Current validation work item JSON")
                .doesNotContain("Current validation report JSON")
                .doesNotContain("Complete one repair batch now")
                .doesNotContain("- repair_get_session_log");
    }

    @Test
    void allowsParentLookupForReferenceRepairs() {
        HealingPromptFactory factory = new HealingPromptFactory(new ObjectMapper().findAndRegisterModules());
        ValidationRepairPhase phase = new ValidationRepairPhase("Order", List.of("Customer"), List.of(ValidationKind.ENTITY));
        ValidationWorkItem workItem = new ValidationWorkItem(
                "violation-1",
                new ValidationTarget("Order", ValidationKind.ENTITY, "ORDER_CUSTOMER_REQUIRED", "236", ""),
                Severity.ERROR,
                "customerId",
                "",
                "Order 236 has no customer.",
                "Attach the order to an existing customer.",
                1,
                List.of("236"),
                List.of("violation-1"),
                false);
        ValidationSummary summary = new ValidationSummary(
                Instant.now(),
                false,
                1,
                1,
                "fingerprint",
                Map.of(Severity.ERROR, 1L),
                Map.of("Order", 1L),
                Map.of(ValidationKind.ENTITY, 1L));

        String prompt = factory.buildPrompt("session-1", 1, phase, workItem, summary);

        assertThat(prompt)
                .contains("Mutable fields: customerId, orderDate, total")
                .contains("dataset_find_records")
                .contains("use dataset_find_records with limit 1 on the required parent entity");
    }

    @Test
    void explainsParentTotalFollowUpForOrderLineAmountRepairs() {
        HealingPromptFactory factory = new HealingPromptFactory(new ObjectMapper().findAndRegisterModules());
        ValidationRepairPhase phase = new ValidationRepairPhase("OrderLine", List.of("Order", "Product"), List.of(ValidationKind.ENTITY));
        ValidationWorkItem workItem = new ValidationWorkItem(
                "violation-1",
                new ValidationTarget("OrderLine", ValidationKind.ENTITY, "ORDER_LINE_QUANTITY_POSITIVE", "935", ""),
                Severity.ERROR,
                "quantity",
                "-15",
                "Order line 935 has a non-positive quantity.",
                "Set quantity to an integer greater than zero.",
                1,
                List.of("935"),
                List.of("violation-1"),
                false);
        ValidationSummary summary = new ValidationSummary(
                Instant.now(),
                false,
                1,
                1,
                "fingerprint",
                Map.of(Severity.ERROR, 1L),
                Map.of("OrderLine", 1L),
                Map.of(ValidationKind.ENTITY, 1L));

        String prompt = factory.buildPrompt("session-1", 1, phase, workItem, summary);

        assertThat(prompt)
                .contains("If repairing an OrderLine amount field changes the parent Order total validation")
                .contains("a later Order work item will handle total")
                .contains("expected follow-up parent Order total validation");
    }
}
