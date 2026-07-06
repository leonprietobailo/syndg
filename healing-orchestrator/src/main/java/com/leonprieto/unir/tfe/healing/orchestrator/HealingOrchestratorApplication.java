package com.leonprieto.unir.tfe.healing.orchestrator;

import com.leonprieto.unir.tfe.healing.orchestrator.config.HealingOrchestratorProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(HealingOrchestratorProperties.class)
public class HealingOrchestratorApplication {

    public static void main(String[] args) {
        SpringApplication.run(HealingOrchestratorApplication.class, args);
    }
}
