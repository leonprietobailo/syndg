package com.leonprieto.unir.tfe.dataset.demo.config;

import com.leonprieto.unir.tfe.dataset.demo.catalog.DemoDatabase;
import com.leonprieto.unir.tfe.dataset.demo.catalog.DemoDatabaseCatalog;
import com.leonprieto.unir.tfe.dataset.demo.catalog.DemoDatabaseCatalogParser;
import com.leonprieto.unir.tfe.dataset.demo.database.DemoRoutingDataSource;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

@Configuration
public class DemoDataSourceConfig {

    @Bean
    DemoDatabaseCatalog demoDatabaseCatalog(DemoDatabaseProperties properties) {
        return new DemoDatabaseCatalogParser().parse(properties.databasesDir());
    }

    @Bean
    DataSource dataSource(DemoDatabaseCatalog catalog) {
        Map<Object, Object> targets = new LinkedHashMap<>();
        for (DemoDatabase database : catalog.databases()) {
            targets.put(database.id(), dataSource(database));
        }
        DemoRoutingDataSource routingDataSource = new DemoRoutingDataSource(catalog.defaultDatabase().id());
        routingDataSource.setTargetDataSources(targets);
        routingDataSource.setDefaultTargetDataSource(targets.get(catalog.defaultDatabase().id()));
        return routingDataSource;
    }

    private DataSource dataSource(DemoDatabase database) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.h2.Driver");
        dataSource.setUrl(database.jdbcUrl());
        dataSource.setUsername("sa");
        dataSource.setPassword("");
        return dataSource;
    }
}
