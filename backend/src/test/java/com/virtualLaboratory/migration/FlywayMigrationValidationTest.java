package com.virtualLaboratory.migration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Isolated Flyway + Hibernate ddl-auto=validate test on ephemeral H2 MODE=MySQL.
 * Note: H2 MODE=MySQL validates SQL syntax and Hibernate mappings only and is NOT
 * proof of TiDB Cloud compatibility (covered separately by ST1-T08).
 */
@SpringBootTest
@ActiveProfiles("flyway-test")
class FlywayMigrationValidationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void flywayV1AppliesCleanlyAndPassesHibernateSchemaValidation() {
        Integer appliedMigrations = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM \"flyway_schema_history\" WHERE \"success\" = TRUE AND \"version\" = '1'",
            Integer.class
        );
        assertEquals(1, appliedMigrations);

        List<String> tableNamesRaw = jdbcTemplate.queryForList(
            "SELECT LOWER(TABLE_NAME) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC'",
            String.class
        );
        Set<String> tableNames = tableNamesRaw.stream().collect(Collectors.toSet());

        Set<String> expectedTables = Set.of(
            "flyway_schema_history",
            "users",
            "revoked_tokens",
            "batches",
            "teacher_profiles",
            "sections",
            "student_profiles",
            "programming_languages",
            "assignments",
            "assignment_sections",
            "submissions"
        );
        for (String expected : expectedTables) {
            assertTrue(tableNames.contains(expected), "Missing expected table: " + expected);
        }

        assertFalse(tableNames.contains("admin"));
        assertFalse(tableNames.contains("deen"));
        assertFalse(tableNames.contains("teacher_performances"));
    }
}
