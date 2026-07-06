package com.leonprieto.unir.tfe.dataset.demo.config;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "demo")
public record DemoDatabaseProperties(Path databasesDir) {
}
