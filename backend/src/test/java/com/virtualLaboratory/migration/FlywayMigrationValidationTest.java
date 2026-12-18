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
 * Isolated Flyway (V1 + V2 + V3) + Hibernate ddl-auto=validate test on ephemeral H2 MODE=MySQL.
 * Note: H2 MODE=MySQL validates SQL syntax and Hibernate mappings only and is NOT
 * proof of TiDB Cloud compatibility (verified separately against TiDB staging).
 */
@SpringBootTest
@ActiveProfiles("flyway-test")
class FlywayMigrationValidationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void flywayV1ToV3ApplyCleanlyAndPassHibernateSchemaValidation() {
        Integer appliedMigrations = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM \"flyway_schema_history\" WHERE \"success\" = TRUE AND \"version\" IN ('1', '2', '3')",
            Integer.class
        );
        assertEquals(3, appliedMigrations);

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
            "departments",
            "batches",
            "teacher_profiles",
            "sections",
            "student_profiles",
            "coordinator_appointments",
            "notifications",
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
        assertTrue(userColumns.contains("rejection_reason"));
        assertTrue(userColumns.contains("reviewed_by_user_id"));
        assertTrue(userColumns.contains("reviewed_at"));
        assertFalse(userColumns.contains("username"));
        assertFalse(userColumns.contains("active"));

        List<String> studentColumns = jdbcTemplate.queryForList(
            "SELECT LOWER(COLUMN_NAME) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = 'PUBLIC' AND LOWER(TABLE_NAME) = 'student_profiles'",
            String.class
        );
        assertTrue(studentColumns.contains("department_id"));
        assertTrue(studentColumns.contains("roll_number"));

        List<String> teacherColumns = jdbcTemplate.queryForList(
            "SELECT LOWER(COLUMN_NAME) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = 'PUBLIC' AND LOWER(TABLE_NAME) = 'teacher_profiles'",
            String.class
        );
        assertTrue(teacherColumns.contains("department_id"));
        assertTrue(teacherColumns.contains("employee_id"));
        assertTrue(teacherColumns.contains("designation"));
    }

    @Test
    void v2AndV3GeneratedColumnsAndCompositeForeignKeysEnforceUniquenessAndTenantIsolation() {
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
        jdbcTemplate.update(
            "INSERT INTO batches (id, college_id, name, `year`, start_date, created_at, updated_at) " +
                "VALUES (9302, 9101, 'Batch A2', 2026, DATE '2026-01-01', ?, ?)",
            now, now
        );
        assertThrows(DataIntegrityViolationException.class, () ->
            jdbcTemplate.update(
                "INSERT INTO sections (id, college_id, name, batch_id, teacher_user_id, created_at, updated_at) " +
                    "VALUES (9401, 9102, 'Cross Tenant Sec', 9301, NULL, ?, ?)",
                now, now
            )
        );

        // Departments in College A & College B
        jdbcTemplate.update(
            "INSERT INTO departments (id, college_id, name, code, active, created_at, updated_at) " +
                "VALUES (9501, 9101, 'Computer Science', 'CSE', TRUE, ?, ?)",
            now, now
        );
        jdbcTemplate.update(
            "INSERT INTO departments (id, college_id, name, code, active, created_at, updated_at) " +
                "VALUES (9502, 9102, 'Computer Science', 'CSE', TRUE, ?, ?)",
            now, now
        );

        // Teachers & Students in College A
        jdbcTemplate.update(
            "INSERT INTO users (id, college_id, full_name, email, password, role, account_status, token_version, created_at, updated_at) " +
                "VALUES (9004, 9101, 'Teacher 1', 't1.mig@test.com', 'hash', 'TEACHER', 'ACTIVE', 0, ?, ?)",
            now, now
        );
        jdbcTemplate.update(
            "INSERT INTO users (id, college_id, full_name, email, password, role, account_status, token_version, created_at, updated_at) " +
                "VALUES (9005, 9101, 'Teacher 2', 't2.mig@test.com', 'hash', 'TEACHER', 'ACTIVE', 0, ?, ?)",
            now, now
        );
        jdbcTemplate.update(
            "INSERT INTO users (id, college_id, full_name, email, password, role, account_status, token_version, created_at, updated_at) " +
                "VALUES (9006, 9101, 'Student 1', 's1.mig@test.com', 'hash', 'STUDENT', 'ACTIVE', 0, ?, ?)",
            now, now
        );
        jdbcTemplate.update(
            "INSERT INTO teacher_profiles (user_id, college_id, department_id, employee_id, designation, created_at, updated_at) " +
                "VALUES (9004, 9101, 9501, 'EMP-001', 'Assistant Professor', ?, ?)",
            now, now
        );
        jdbcTemplate.update(
            "INSERT INTO teacher_profiles (user_id, college_id, department_id, employee_id, designation, created_at, updated_at) " +
                "VALUES (9005, 9101, 9501, 'EMP-002', NULL, ?, ?)",
            now, now
        );

        // Cross-college department FK rejected on student_profiles
        assertThrows(DataIntegrityViolationException.class, () ->
            jdbcTemplate.update(
                "INSERT INTO student_profiles (user_id, college_id, department_id, roll_number, batch_id, section_id, created_at, updated_at) " +
                    "VALUES (9006, 9101, 9502, 'ROLL-001', NULL, NULL, ?, ?)",
                now, now
            )
        );
        jdbcTemplate.update(
            "INSERT INTO student_profiles (user_id, college_id, department_id, roll_number, batch_id, section_id, created_at, updated_at) " +
                "VALUES (9006, 9101, 9501, 'ROLL-001', NULL, NULL, ?, ?)",
            now, now
        );

        // Batch-scoped Coordinator: Teacher 1 can coordinate Batch 9301 and Batch 9302, while a 2nd active coordinator on Batch 9301 is rejected
        jdbcTemplate.update(
            "INSERT INTO coordinator_appointments (id, college_id, batch_id, teacher_user_id, active, appointed_by_user_id, appointed_at) " +
                "VALUES (9601, 9101, 9301, 9004, TRUE, 9002, ?)",
            now
        );
        jdbcTemplate.update(
            "INSERT INTO coordinator_appointments (id, college_id, batch_id, teacher_user_id, active, appointed_by_user_id, appointed_at) " +
                "VALUES (9602, 9101, 9302, 9004, TRUE, 9002, ?)",
            now
        );
        assertThrows(DataIntegrityViolationException.class, () ->
            jdbcTemplate.update(
                "INSERT INTO coordinator_appointments (id, college_id, batch_id, teacher_user_id, active, appointed_by_user_id, appointed_at) " +
                    "VALUES (9603, 9101, 9301, 9005, TRUE, 9002, ?)",
                now
            )
        );
        // Historical inactive row on Batch 9301 is permitted alongside the single active row
        jdbcTemplate.update(
            "INSERT INTO coordinator_appointments (id, college_id, batch_id, teacher_user_id, active, appointed_by_user_id, appointed_at, revoked_by_user_id, revoked_at, revoke_reason) " +
                "VALUES (9604, 9101, 9301, 9005, FALSE, 9002, ?, 9002, ?, 'Rotated')",
            now, now
        );
        // Cross-college coordinator_appointments -> teacher_profiles FK rejected
        assertThrows(DataIntegrityViolationException.class, () ->
            jdbcTemplate.update(
                "INSERT INTO coordinator_appointments (id, college_id, batch_id, teacher_user_id, active, appointed_by_user_id, appointed_at) " +
                    "VALUES (9605, 9102, 9301, 9004, TRUE, 9002, ?)",
                now
            )
        );

        // Cleanup
        jdbcTemplate.update("DELETE FROM coordinator_appointments WHERE id IN (9601, 9602, 9604)");
        jdbcTemplate.update("DELETE FROM student_profiles WHERE user_id = 9006");
        jdbcTemplate.update("DELETE FROM teacher_profiles WHERE user_id IN (9004, 9005)");
        jdbcTemplate.update("DELETE FROM users WHERE id IN (9004, 9005, 9006)");
        jdbcTemplate.update("DELETE FROM departments WHERE id IN (9501, 9502)");
        jdbcTemplate.update("DELETE FROM dean_appointments WHERE id = 9201");
        jdbcTemplate.update("DELETE FROM batches WHERE id IN (9301, 9302)");
        jdbcTemplate.update("DELETE FROM users WHERE id IN (9002, 9003)");
        jdbcTemplate.update("DELETE FROM colleges WHERE id IN (9101, 9102)");
        jdbcTemplate.update("DELETE FROM users WHERE id = 9001");
    }
}
