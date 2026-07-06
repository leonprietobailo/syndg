package com.leonprieto.unir.tfe.validation.core;

import java.time.Clock;

public record ValidationContext(Clock clock) {

    public ValidationContext {
        clock = clock == null ? Clock.systemUTC() : clock;
    }

    public static ValidationContext system() {
        return new ValidationContext(Clock.systemUTC());
    }
}
