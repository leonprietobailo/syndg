package com.leonprieto.unir.tfe.dataset.demo.catalog;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class DemoDatabaseCatalogParser {

    private static final Set<String> REQUIRED_HEADERS =
            Set.of("id", "nombre", "archivo", "descripcion", "predeterminada");
    private static final String ID_PATTERN = "[A-Za-z0-9._-]+";

    public DemoDatabaseCatalog parse(Path databasesDir) {
        Path normalizedDir = databasesDir.toAbsolutePath().normalize();
        Path readme = normalizedDir.resolve("README.md");
        if (!Files.isRegularFile(readme)) {
            throw new IllegalArgumentException("Demo database catalog README was not found: " + readme);
        }
        try {
            return parse(normalizedDir, Files.readString(readme, StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new IllegalArgumentException("Could not read demo database catalog: " + readme, ex);
        }
    }

    public DemoDatabaseCatalog parse(Path databasesDir, String markdown) {
        Path normalizedDir = databasesDir.toAbsolutePath().normalize();
        List<String> lines = markdown == null ? List.of() : markdown.lines().toList();
        int headerIndex = findHeader(lines);
        if (headerIndex < 0) {
            throw new IllegalArgumentException("README.md must contain a database table with headers: "
                    + REQUIRED_HEADERS);
        }

        List<String> headers = parseCells(lines.get(headerIndex)).stream()
                .map(this::normalizeHeader)
                .toList();
        Map<String, Integer> headerIndexes = headerIndexes(headers);
        validateRequiredHeaders(headerIndexes);

        Set<String> ids = new LinkedHashSet<>();
        List<DemoDatabase> databases = new ArrayList<>();
        for (int index = headerIndex + 1; index < lines.size(); index++) {
            String line = lines.get(index);
            if (!line.contains("|")) {
                if (!databases.isEmpty()) {
                    break;
                }
                continue;
            }
            List<String> cells = parseCells(line);
            if (isSeparatorRow(cells)) {
                continue;
            }
            DemoDatabase database = parseDatabase(normalizedDir, headerIndexes, cells, index + 1);
            if (!ids.add(database.id())) {
                throw new IllegalArgumentException("Duplicate demo database id in README.md: " + database.id());
            }
            databases.add(database);
        }
        return new DemoDatabaseCatalog(databases);
    }

    private int findHeader(List<String> lines) {
        for (int index = 0; index < lines.size(); index++) {
            List<String> cells = parseCells(lines.get(index)).stream()
                    .map(this::normalizeHeader)
                    .toList();
            if (cells.containsAll(REQUIRED_HEADERS)) {
                return index;
            }
        }
        return -1;
    }

    private Map<String, Integer> headerIndexes(List<String> headers) {
        Map<String, Integer> indexes = new HashMap<>();
        for (int index = 0; index < headers.size(); index++) {
            indexes.put(headers.get(index), index);
        }
        return indexes;
    }

    private void validateRequiredHeaders(Map<String, Integer> headerIndexes) {
        if (!headerIndexes.keySet().containsAll(REQUIRED_HEADERS)) {
            throw new IllegalArgumentException("README.md database table is missing required headers: "
                    + REQUIRED_HEADERS);
        }
    }

    private DemoDatabase parseDatabase(
            Path databasesDir,
            Map<String, Integer> headerIndexes,
            List<String> cells,
            int lineNumber) {
        String id = requiredCell(headerIndexes, cells, "id", lineNumber);
        String name = requiredCell(headerIndexes, cells, "nombre", lineNumber);
        String file = requiredCell(headerIndexes, cells, "archivo", lineNumber);
        String description = cell(headerIndexes, cells, "descripcion");
        boolean defaultDatabase = parseBoolean(requiredCell(
                headerIndexes, cells, "predeterminada", lineNumber), lineNumber);
        if (!id.matches(ID_PATTERN)) {
            throw new IllegalArgumentException("Invalid demo database id at README.md line " + lineNumber + ": " + id);
        }
        Path basePath = databasesDir.resolve(file).normalize();
        if (!basePath.startsWith(databasesDir)) {
            throw new IllegalArgumentException("Database file must stay inside the demo databases directory: " + file);
        }
        Path mvDbPath = Path.of(basePath.toString() + ".mv.db");
        if (!Files.isRegularFile(mvDbPath)) {
            throw new IllegalArgumentException("Demo database file was not found: " + mvDbPath);
        }
        return new DemoDatabase(id, name, file, description, defaultDatabase, basePath);
    }

    private String requiredCell(
            Map<String, Integer> headerIndexes,
            List<String> cells,
            String header,
            int lineNumber) {
        String value = cell(headerIndexes, cells, header);
        if (value.isBlank()) {
            throw new IllegalArgumentException("Missing " + header + " at README.md line " + lineNumber);
        }
        return value;
    }

    private String cell(Map<String, Integer> headerIndexes, List<String> cells, String header) {
        int index = headerIndexes.get(header);
        return index < cells.size() ? cells.get(index).trim() : "";
    }

    private boolean parseBoolean(String value, int lineNumber) {
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (Set.of("true", "yes", "si", "sí", "1").contains(normalized)) {
            return true;
        }
        if (Set.of("false", "no", "0").contains(normalized)) {
            return false;
        }
        throw new IllegalArgumentException("Invalid predeterminada value at README.md line " + lineNumber
                + ": " + value);
    }

    private boolean isSeparatorRow(List<String> cells) {
        return !cells.isEmpty() && cells.stream()
                .allMatch(cell -> cell.trim().matches(":?-{3,}:?"));
    }

    private List<String> parseCells(String line) {
        if (line == null || !line.contains("|")) {
            return List.of();
        }
        String normalized = line.trim();
        if (normalized.startsWith("|")) {
            normalized = normalized.substring(1);
        }
        if (normalized.endsWith("|")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        String[] parts = normalized.split("\\|", -1);
        List<String> cells = new ArrayList<>(parts.length);
        for (String part : parts) {
            cells.add(part.trim());
        }
        return cells;
    }

    private String normalizeHeader(String header) {
        return header.trim().toLowerCase(Locale.ROOT);
    }
}
