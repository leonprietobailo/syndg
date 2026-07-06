package com.leonprieto.unir.tfe.dataset.demo.catalog;

import java.nio.file.Path;

public record DemoDatabase(
        String id,
        String name,
        String file,
        String description,
        boolean defaultDatabase,
        Path basePath) {

    public Path mvDbPath() {
        return Path.of(basePath.toString() + ".mv.db");
    }

    public String jdbcUrl() {
        return "jdbc:h2:file:" + basePath.toAbsolutePath().normalize()
                + ";IFEXISTS=TRUE;ACCESS_MODE_DATA=r;DB_CLOSE_ON_EXIT=FALSE";
    }

    public DemoDatabaseOption toOption() {
        return new DemoDatabaseOption(id, name, description, defaultDatabase);
    }
}
