package com.virtualLaboratory.migration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Isolated Flyway (V1 + V2) + Hibernate ddl-auto=validate test on ephemeral H2 MODE=MySQL.
 * Note: H2 MODE=MySQL validates SQL syntax and Hibernate mappings only and is NOT
 * proof of TiDB Cloud compatibility (verified separately against TiDB staging).
 */
@SpringBootTest
@ActiveProfiles("flyway-test")
class FlywayMigrationValidationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void flywayV1AndV2ApplyCleanlyAndPassHibernateSchemaValidation() {
        Integer appliedMigrations = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM \"flyway_schema_history\" WHERE \"success\" = TRUE AND \"version\" IN ('1', '2')",
            Integer.class
        );
        assertEquals(2, appliedMigrations);

        List<String> tableNamesRaw = jdbcTemplate.queryForList(
            "SELECT LOWER(TABLE_NAME) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC'",
            String.class
        );
        Set<String> tableNames = tableNamesRaw.stream().collect(Collectors.toSet());

        Set<String> expectedTables = Set.of(
            "flyway_schema_history",
            "email_reservations",
            "colleges",
            "college_registration_requests",
            "dean_appointments",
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

        List<String> userColumns = jdbcTemplate.queryForList(
            "SELECT LOWER(COLUMN_NAME) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = 'PUBLIC' AND LOWER(TABLE_NAME) = 'users'",
            String.class
        );
        assertTrue(userColumns.contains("college_id"));
        assertTrue(userColumns.contains("account_status"));
        assertFalse(userColumns.contains("username"));
        assertFalse(userColumns.contains("active"));
    }

    @Test
    void v2GeneratedColumnsAndCompositeForeignKeysEnforceUniquenessAndTenantIsolation() {
        Timestamp now = Timestamp.from(Instant.now());

        // Seed GLOBAL_ADMIN, College A & B, Dean A & B
        jdbcTemplate.update(
            "INSERT INTO users (id, college_id, full_name, email, password, role, account_status, token_version, created_at, updated_at) " +
                "VALUES (9001, NULL, 'GA', 'ga.mig@test.com', 'hash', 'GLOBAL_ADMIN', 'ACTIVE', 0, ?, ?)",
            now, now
        );
        jdbcTemplate.update(
            "INSERT INTO colleges (id, name, code, official_email, status, approved_by_user_id, approved_at, created_at, updated_at) " +
                "VALUES (9101, 'College A', 'CA', 'ca@test.com', 'ACTIVE', 9001, ?, ?, ?)",
            now, now, now
        );
        jdbcTemplate.update(
            "INSERT INTO colleges (id, name, code, official_email, status, approved_by_user_id, approved_at, created_at, updated_at) " +
                "VALUES (9102, 'College B', 'CB', 'cb@test.com', 'ACTIVE', 9001, ?, ?, ?)",
            now, now, now
        );
        jdbcTemplate.update(
            "INSERT INTO users (id, college_id, full_name, email, password, role, account_status, token_version, created_at, updated_at) " +
                "VALUES (9002, 9101, 'Dean A', 'deana.mig@test.com', 'hash', 'DEAN', 'ACTIVE', 0, ?, ?)",
            now, now
        );
        jdbcTemplate.update(
            "INSERT INTO users (id, college_id, full_name, email, password, role, account_status, token_version, created_at, updated_at) " +
                "VALUES (9003, 9101, 'Dean A2', 'deana2.mig@test.com', 'hash', 'DEAN', 'ACTIVE', 0, ?, ?)",
            now, now
        );

        // Generated column uq_dean_active_college rejects second active Dean in same college
        jdbcTemplate.update(
            "INSERT INTO dean_appointments (id, college_id, user_id, designation, active, appointed_by_user_id, appointed_at, created_at) " +
                "VALUES (9201, 9101, 9002, 'Dean', TRUE, 9001, ?, ?)",
            now, now
        );
        assertThrows(DataIntegrityViolationException.class, () ->
            jdbcTemplate.update(
                "INSERT INTO dean_appointments (id, college_id, user_id, designation, active, appointed_by_user_id, appointed_at, created_at) " +
                    "VALUES (9202, 9101, 9003, 'Dean', TRUE, 9001, ?, ?)",
                now, now
            )
        );

        // Composite FK rejects cross-college Batch -> Section link
        jdbcTemplate.update(
            "INSERT INTO batches (id, college_id, name, `year`, start_date, created_at, updated_at) " +
                "VALUES (9301, 9101, 'Batch A', 2026, DATE '2026-01-01', ?, ?)",
            now, now
        );
        assertThrows(DataIntegrityViolationException.class, () ->
            jdbcTemplate.update(
                "INSERT INTO sections (id, college_id, name, batch_id, teacher_user_id, created_at, updated_at) " +
                    "VALUES (9401, 9102, 'Cross Tenant Sec', 9301, NULL, ?, ?)",
                now, now
            )
        );

        // Cleanup
        jdbcTemplate.update("DELETE FROM dean_appointments WHERE id = 9201");
        jdbcTemplate.update("DELETE FROM batches WHERE id = 9301");
        jdbcTemplate.update("DELETE FROM users WHERE id IN (9002, 9003)");
        jdbcTemplate.update("DELETE FROM colleges WHERE id IN (9101, 9102)");
        jdbcTemplate.update("DELETE FROM users WHERE id = 9001");
    }
}
