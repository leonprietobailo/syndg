package com.leonprieto.unir.tfe.dataset.demo.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DemoDatabaseCatalogParserTest {

    private final DemoDatabaseCatalogParser parser = new DemoDatabaseCatalogParser();

    @TempDir
    private Path tempDir;

    @Test
    void parsesMarkdownCatalogAndDefaultDatabase() throws IOException {
        databaseFile("demo-a/dataset");
        databaseFile("demo-b/dataset");
        String markdown = """
                # Demo Databases

                | id | nombre | archivo | descripcion | predeterminada |
                |---|---|---|---|---|
                | demo-a | Demo A | demo-a/dataset | Primera demo | true |
                | demo-b | Demo B | demo-b/dataset | Segunda demo | false |
                """;

        DemoDatabaseCatalog catalog = parser.parse(tempDir, markdown);

        assertThat(catalog.databases()).hasSize(2);
        assertThat(catalog.defaultDatabase().id()).isEqualTo("demo-a");
        assertThat(catalog.resolve(null).id()).isEqualTo("demo-a");
        assertThat(catalog.resolve("demo-b").name()).isEqualTo("Demo B");
    }

    @Test
    void rejectsCatalogWithoutDefaultDatabase() throws IOException {
        databaseFile("demo-a/dataset");
        String markdown = """
                | id | nombre | archivo | descripcion | predeterminada |
                |---|---|---|---|---|
                | demo-a | Demo A | demo-a/dataset | Primera demo | false |
                """;

        assertThatThrownBy(() -> parser.parse(tempDir, markdown))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Exactly one demo database");
    }

    @Test
    void rejectsRowsWithMissingRequiredValues() {
        String markdown = """
                | id | nombre | archivo | descripcion | predeterminada |
                |---|---|---|---|---|
                | demo-a | Demo A |  | Primera demo | true |
                """;

        assertThatThrownBy(() -> parser.parse(tempDir, markdown))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Missing archivo");
    }

    @Test
    void rejectsDuplicateIds() throws IOException {
        databaseFile("demo-a/dataset");
        String markdown = """
                | id | nombre | archivo | descripcion | predeterminada |
                |---|---|---|---|---|
                | demo-a | Demo A | demo-a/dataset | Primera demo | true |
                | demo-a | Demo A copia | demo-a/dataset | Segunda demo | false |
                """;

        assertThatThrownBy(() -> parser.parse(tempDir, markdown))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duplicate demo database id");
    }

    @Test
    void rejectsDatabaseFilesOutsideCatalogDirectory() {
        String markdown = """
                | id | nombre | archivo | descripcion | predeterminada |
                |---|---|---|---|---|
                | demo-a | Demo A | ../dataset | Primera demo | true |
                """;

        assertThatThrownBy(() -> parser.parse(tempDir, markdown))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("inside the demo databases directory");
    }

    private void databaseFile(String h2BasePath) throws IOException {
        Path base = tempDir.resolve(h2BasePath);
        Files.createDirectories(base.getParent());
        Files.writeString(Path.of(base + ".mv.db"), "");
    }
}
