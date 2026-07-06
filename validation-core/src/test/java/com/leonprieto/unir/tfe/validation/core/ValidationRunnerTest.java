package com.leonprieto.unir.tfe.validation.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ValidationRunnerTest {

    @Test
    void aggregatesViolationsFromRules() {
        ValidationRule<String> rule = new ValidationRule<>() {
            @Override
            public String ruleId() {
                return "TEXT_NOT_EMPTY";
            }

            @Override
            public String description() {
                return "Text must not be empty";
            }

            @Override
            public List<ValidationViolation> validate(String target, ValidationContext context) {
                return target.isBlank()
                        ? List.of(ValidationViolation.of("Text", "sample", ruleId(), Severity.ERROR,
                                "value", target, "The text value is blank.", "Provide a non-empty value."))
                        : List.of();
            }
        };

        ValidationReport report = new ValidationRunner<String>().run(List.of(rule), " ", ValidationContext.system());

        assertFalse(report.valid());
        assertEquals(1, report.totalViolations());
        assertEquals(1, report.blockingViolations());
    }

    @Test
    void serializesReportWithStableViolationIds() throws Exception {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        ValidationViolation first = ValidationViolation.of("Customer", 1, "CUSTOMER_EMAIL_REQUIRED",
                Severity.ERROR, "email", "", "Customer email is missing.", "Set a valid email.");
        ValidationViolation second = ValidationViolation.of("Customer", 1, "CUSTOMER_EMAIL_REQUIRED",
                Severity.ERROR, "email", "", "Customer email is missing.", "Set a valid email.");
        ValidationReport report = new ValidationReport(Instant.parse("2026-05-16T00:00:00Z"), List.of(first));

        assertEquals(first.violationId(), second.violationId());
        assertTrue(mapper.writeValueAsString(report).contains("CUSTOMER_EMAIL_REQUIRED"));
    }

    @Test
    void fingerprintsViolationsWithStableCompactHash() {
        ValidationViolation first = ValidationViolation.of("Customer", 1, "CUSTOMER_EMAIL_REQUIRED",
                Severity.ERROR, "email", "", "Customer email is missing.", "Set a valid email.");
        ValidationViolation second = ValidationViolation.of("Product", 2, "PRODUCT_SKU_REQUIRED",
                Severity.ERROR, "sku", "", "Product SKU is missing.", "Set a valid SKU.");

        ValidationReport report = ValidationReport.from(List.of(first, second));
        ValidationReport reversedReport = ValidationReport.from(List.of(second, first));

        assertEquals(64, report.fingerprint().length());
        assertEquals(report.fingerprint(), reversedReport.fingerprint());
        assertNotEquals(report.fingerprint(), first.violationId());
        assertEquals("", ValidationReport.empty().fingerprint());
    }
}
