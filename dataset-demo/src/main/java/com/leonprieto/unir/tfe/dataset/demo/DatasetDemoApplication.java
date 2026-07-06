package com.leonprieto.unir.tfe.dataset.demo;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {
        "com.leonprieto.unir.tfe.dataset.demo",
        "com.leonprieto.unir.tfe.dataset.model.metadata",
        "com.leonprieto.unir.tfe.dataset.model.validation"
})
@ConfigurationPropertiesScan
@EntityScan("com.leonprieto.unir.tfe.dataset.model")
@EnableJpaRepositories("com.leonprieto.unir.tfe.dataset.model.repository")
public class DatasetDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(DatasetDemoApplication.class, args);
    }

    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
