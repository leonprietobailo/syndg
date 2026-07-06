package com.leonprieto.unir.tfe.dataset.demo.controller;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.leonprieto.unir.tfe.dataset.demo.DatasetDemoApplication;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(classes = DatasetDemoApplication.class, properties = {
        "debug=false",
        "logging.level.root=WARN",
        "spring.main.log-startup-info=false",
        "spring.jpa.open-in-view=false"
})
@AutoConfigureMockMvc
class DatasetDemoIntegrationTest {

    private static final Path DATABASES_DIR = createDatabases();

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void demoProperties(DynamicPropertyRegistry registry) {
        registry.add("demo.databases-dir", () -> DATABASES_DIR.toString());
    }

    @Test
    void listsCatalogDatabases() throws Exception {
        mockMvc.perform(get("/api/demo/databases"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value("demo-a"))
                .andExpect(jsonPath("$[0].defaultDatabase").value(true));
    }

    @Test
    void selectedDatabaseChangesReturnedRecords() throws Exception {
        mockMvc.perform(get("/api/demo/dataset/Customer").param("db", "demo-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Alice A"));

        mockMvc.perform(get("/api/demo/dataset/Customer").param("db", "demo-b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Bea B"));
    }

    @Test
    void rejectsUnknownDatabaseWithNotFound() throws Exception {
        mockMvc.perform(get("/api/demo/validation/summary").param("db", "missing-db"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Demo database was not found: missing-db"));
    }

    @Test
    void validationSummaryAndReportRunReadonlyForSelectedDatabase() throws Exception {
        mockMvc.perform(get("/api/demo/validation/summary").param("db", "demo-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalViolations").value(0));

        mockMvc.perform(get("/api/demo/validation/report").param("db", "demo-b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.violations", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$.violations[0].entityType").value("Customer"));
    }

    @Test
    void latestRepairLogReturnsOperationsWhenPresentAndEmptyLogOtherwise() throws Exception {
        mockMvc.perform(get("/api/demo/repairs/latest/log").param("db", "demo-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.operations", hasSize(1)))
                .andExpect(jsonPath("$.operations[0].operationType").value("UPDATE_FIELD"));

        mockMvc.perform(get("/api/demo/repairs/latest/log").param("db", "demo-b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.operations", empty()));
    }

    @Test
    void writeEndpointsAreNotExposed() throws Exception {
        mockMvc.perform(post("/api/demo/validation/report").param("db", "demo-a"))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(post("/api/demo/dataset/initializations/random").param("db", "demo-a"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/healing/runs"))
                .andExpect(status().isNotFound());
    }

    private static Path createDatabases() {
        try {
            Path directory = Files.createTempDirectory("dataset-demo-test-");
            writeCatalog(directory);
            createDatabase(directory.resolve("demo-a/dataset"), "Alice A", "alice.a@example.com", true);
            createDatabase(directory.resolve("demo-b/dataset"), "Bea B", "", false);
            return directory;
        } catch (Exception ex) {
            throw new IllegalStateException("Could not create demo test databases", ex);
        }
    }

    private static void writeCatalog(Path directory) throws Exception {
        Files.writeString(directory.resolve("README.md"), """
                | id | nombre | archivo | descripcion | predeterminada |
                |---|---|---|---|---|
                | demo-a | Demo A | demo-a/dataset | Dataset A | true |
                | demo-b | Demo B | demo-b/dataset | Dataset B | false |
                """);
    }

    private static void createDatabase(
            Path basePath,
            String customerName,
            String customerEmail,
            boolean includeAuditLog) throws Exception {
        Files.createDirectories(basePath.getParent());
        try (Connection connection = DriverManager.getConnection(
                "jdbc:h2:file:" + basePath.toAbsolutePath().normalize()
                        + ";DB_CLOSE_ON_EXIT=FALSE",
                "sa",
                "")) {
            createSchema(connection);
            insertSemanticDataset(connection, customerName, customerEmail);
            if (includeAuditLog) {
                insertAuditLog(connection);
            }
        }
    }

    private static void createSchema(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE CUSTOMERS(
                        ID BIGINT GENERATED BY DEFAULT AS IDENTITY NOT NULL,
                        EMAIL CHARACTER VARYING(255),
                        NAME CHARACTER VARYING(255) NOT NULL,
                        VERSION BIGINT,
                        PRIMARY KEY(ID)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE PRODUCTS(
                        ID BIGINT GENERATED BY DEFAULT AS IDENTITY NOT NULL,
                        NAME CHARACTER VARYING(255) NOT NULL,
                        PRICE NUMERIC(38, 2),
                        SKU CHARACTER VARYING(255),
                        VERSION BIGINT,
                        PRIMARY KEY(ID)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE CUSTOMER_ORDERS(
                        ID BIGINT GENERATED BY DEFAULT AS IDENTITY NOT NULL,
                        ORDER_DATE DATE,
                        TOTAL NUMERIC(38, 2),
                        VERSION BIGINT,
                        CUSTOMER_ID BIGINT,
                        PRIMARY KEY(ID)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE ORDER_LINES(
                        ID BIGINT GENERATED BY DEFAULT AS IDENTITY NOT NULL,
                        LINE_NUMBER INTEGER NOT NULL,
                        QUANTITY INTEGER NOT NULL,
                        UNIT_PRICE NUMERIC(38, 2),
                        VERSION BIGINT,
                        ORDER_ID BIGINT NOT NULL,
                        PRODUCT_ID BIGINT,
                        PRIMARY KEY(ID)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE REPAIR_SESSION(
                        ID CHARACTER VARYING(255) NOT NULL,
                        COMPLETED_AT TIMESTAMP(6) WITH TIME ZONE,
                        CREATED_AT TIMESTAMP(6) WITH TIME ZONE,
                        FINAL_VIOLATION_COUNT INTEGER,
                        INITIAL_VIOLATION_COUNT INTEGER,
                        NOTES CHARACTER VARYING(4000),
                        STATUS CHARACTER VARYING(255) NOT NULL,
                        PRIMARY KEY(ID)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE REPAIR_ITERATION(
                        ID BIGINT GENERATED BY DEFAULT AS IDENTITY NOT NULL,
                        AFTER_REPORT CHARACTER LARGE OBJECT,
                        BEFORE_REPORT CHARACTER LARGE OBJECT,
                        CREATED_AT TIMESTAMP(6) WITH TIME ZONE,
                        ITERATION_NUMBER INTEGER,
                        PROMPT_SUMMARY CHARACTER LARGE OBJECT,
                        SESSION_ID CHARACTER VARYING(255),
                        STATUS CHARACTER VARYING(255),
                        PRIMARY KEY(ID)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE REPAIR_OPERATION_LOG(
                        ID BIGINT GENERATED BY DEFAULT AS IDENTITY NOT NULL,
                        AFTER_SNAPSHOT CHARACTER LARGE OBJECT,
                        BEFORE_SNAPSHOT CHARACTER LARGE OBJECT,
                        CREATED_AT TIMESTAMP(6) WITH TIME ZONE,
                        ENTITY_ID CHARACTER VARYING(255),
                        ENTITY_TYPE CHARACTER VARYING(255),
                        ERROR_MESSAGE CHARACTER LARGE OBJECT,
                        ITERATION_NUMBER INTEGER,
                        OPERATION_TYPE CHARACTER VARYING(255),
                        REASON CHARACTER LARGE OBJECT,
                        SESSION_ID CHARACTER VARYING(255),
                        STATUS CHARACTER VARYING(255),
                        PRIMARY KEY(ID)
                    )
                    """);
            statement.execute("""
                    ALTER TABLE CUSTOMER_ORDERS
                    ADD CONSTRAINT FK_DEMO_ORDER_CUSTOMER FOREIGN KEY(CUSTOMER_ID) REFERENCES CUSTOMERS(ID)
                    """);
            statement.execute("""
                    ALTER TABLE ORDER_LINES
                    ADD CONSTRAINT FK_DEMO_LINE_ORDER FOREIGN KEY(ORDER_ID) REFERENCES CUSTOMER_ORDERS(ID)
                    """);
            statement.execute("""
                    ALTER TABLE ORDER_LINES
                    ADD CONSTRAINT FK_DEMO_LINE_PRODUCT FOREIGN KEY(PRODUCT_ID) REFERENCES PRODUCTS(ID)
                    """);
        }
    }

    private static void insertSemanticDataset(Connection connection, String customerName, String customerEmail)
            throws SQLException {
        try (PreparedStatement customer = connection.prepareStatement("""
                INSERT INTO CUSTOMERS(ID, VERSION, NAME, EMAIL) VALUES (1, 0, ?, ?)
                """);
                PreparedStatement product = connection.prepareStatement("""
                        INSERT INTO PRODUCTS(ID, VERSION, NAME, SKU, PRICE) VALUES (1, 0, 'Notebook', 'SKU-1', ?)
                        """);
                PreparedStatement order = connection.prepareStatement("""
                        INSERT INTO CUSTOMER_ORDERS(ID, VERSION, CUSTOMER_ID, ORDER_DATE, TOTAL)
                        VALUES (1, 0, 1, DATE '2020-01-01', ?)
                        """);
                PreparedStatement line = connection.prepareStatement("""
                        INSERT INTO ORDER_LINES(
                            ID, VERSION, ORDER_ID, PRODUCT_ID, LINE_NUMBER, QUANTITY, UNIT_PRICE)
                        VALUES (1, 0, 1, 1, 1, 2, ?)
                        """)) {
            customer.setString(1, customerName);
            customer.setString(2, customerEmail);
            customer.executeUpdate();

            product.setBigDecimal(1, new BigDecimal("10.00"));
            product.executeUpdate();

            order.setBigDecimal(1, new BigDecimal("20.00"));
            order.executeUpdate();

            line.setBigDecimal(1, new BigDecimal("10.00"));
            line.executeUpdate();
        }
    }

    private static void insertAuditLog(Connection connection) throws SQLException {
        try (PreparedStatement session = connection.prepareStatement("""
                INSERT INTO REPAIR_SESSION(
                    ID, STATUS, CREATED_AT, COMPLETED_AT, INITIAL_VIOLATION_COUNT, FINAL_VIOLATION_COUNT, NOTES)
                VALUES (
                    'session-a',
                    'COMPLETED',
                    TIMESTAMP WITH TIME ZONE '2026-01-01 10:00:00+00',
                    TIMESTAMP WITH TIME ZONE '2026-01-01 10:01:00+00',
                    1,
                    0,
                    'integration test')
                """);
                PreparedStatement operation = connection.prepareStatement("""
                        INSERT INTO REPAIR_OPERATION_LOG(
                            SESSION_ID, ITERATION_NUMBER, OPERATION_TYPE, ENTITY_TYPE, ENTITY_ID, STATUS,
                            REASON, BEFORE_SNAPSHOT, AFTER_SNAPSHOT, ERROR_MESSAGE, CREATED_AT)
                        VALUES (
                            'session-a',
                            1,
                            'UPDATE_FIELD',
                            'Customer',
                            '1',
                            'APPLIED',
                            'Fix email',
                            ?,
                            ?,
                            NULL,
                            TIMESTAMP WITH TIME ZONE '2026-01-01 10:00:30+00')
                        """)) {
            session.executeUpdate();
            operation.setString(1, "{\"entityType\":\"Customer\",\"id\":1,\"email\":\"\"}");
            operation.setString(2, "{\"entityType\":\"Customer\",\"id\":1,\"email\":\"alice.a@example.com\"}");
            operation.executeUpdate();
        }
    }
}
