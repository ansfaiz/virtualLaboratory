package com.virtualLaboratory.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MigrationSafetyValidatorTest {

    @Test
    void defaultApplicationPropertiesKeepFlywayDisabled() throws Exception {
        Properties props = new Properties();
        try (var in = Files.newInputStream(Path.of("src/main/resources/application.properties"))) {
            props.load(in);
        }
        assertEquals("false", props.getProperty("spring.flyway.enabled"));
        assertEquals("update", props.getProperty("spring.jpa.hibernate.ddl-auto"));
        assertEquals("${DB_URL}", props.getProperty("spring.datasource.url"));
    }

    @Test
    void migrationProfilePropertiesRequireDedicatedNonFallbackVars() throws Exception {
        Properties props = new Properties();
        try (var in = new ClassPathResource("application-migration.properties").getInputStream()) {
            props.load(in);
        }
        assertEquals("true", props.getProperty("spring.flyway.enabled"));
        assertEquals("false", props.getProperty("spring.flyway.baseline-on-migrate"));
        assertEquals("validate", props.getProperty("spring.jpa.hibernate.ddl-auto"));
        assertEquals("${MIGRATION_DB_URL}", props.getProperty("spring.datasource.url"));
        assertEquals("${MIGRATION_DB_USERNAME}", props.getProperty("spring.datasource.username"));
        assertEquals("${MIGRATION_DB_PASSWORD}", props.getProperty("spring.datasource.password"));
    }

    @Test
    void validatorFailsWhenMigrationVarsMissingEvenIfDbUrlIsPresent() {
        MigrationSafetyValidator validator = new MigrationSafetyValidator();
        MockEnvironment env = new MockEnvironment()
            .withProperty("DB_URL", "jdbc:mysql://prod-like:4000/legacy")
            .withProperty("DB_USERNAME", "legacy_user")
            .withProperty("DB_PASSWORD", "legacy_pass");
        validator.setEnvironment(env);

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> validator.postProcessBeanFactory(new DefaultListableBeanFactory())
        );
        assertTrue(ex.getMessage().contains("MIGRATION_DB_URL"));
    }

    @Test
    void validatorFailsWhenMigrationUrlMatchesDbUrl() {
        MigrationSafetyValidator validator = new MigrationSafetyValidator();
        MockEnvironment env = new MockEnvironment()
            .withProperty("DB_URL", "jdbc:mysql://host:4000/vls")
            .withProperty("MIGRATION_DB_URL", "jdbc:mysql://host:4000/vls")
            .withProperty("MIGRATION_DB_USERNAME", "mig_user")
            .withProperty("MIGRATION_DB_PASSWORD", "mig_pass");
        validator.setEnvironment(env);

        assertThrows(
            IllegalStateException.class,
            () -> validator.postProcessBeanFactory(new DefaultListableBeanFactory())
        );
    }

    @Test
    void validatorFailsWhenBaselineOnMigrateEnabled() {
        MigrationSafetyValidator validator = new MigrationSafetyValidator();
        MockEnvironment env = new MockEnvironment()
            .withProperty("MIGRATION_DB_URL", "jdbc:mysql://isolated-host:4000/vls_clean")
            .withProperty("MIGRATION_DB_USERNAME", "mig_user")
            .withProperty("MIGRATION_DB_PASSWORD", "mig_pass")
            .withProperty("spring.flyway.baseline-on-migrate", "true");
        validator.setEnvironment(env);

        assertThrows(
            IllegalStateException.class,
            () -> validator.postProcessBeanFactory(new DefaultListableBeanFactory())
        );
    }

    @Test
    void validatorPassesWithIsolatedMigrationConfig() {
        MigrationSafetyValidator validator = new MigrationSafetyValidator();
        MockEnvironment env = new MockEnvironment()
            .withProperty("DB_URL", "jdbc:mysql://legacy-host:4000/vls_legacy")
            .withProperty("MIGRATION_DB_URL", "jdbc:mysql://isolated-host:4000/vls_clean")
            .withProperty("MIGRATION_DB_USERNAME", "mig_user")
            .withProperty("MIGRATION_DB_PASSWORD", "");
        validator.setEnvironment(env);

        assertDoesNotThrow(() -> validator.postProcessBeanFactory(new DefaultListableBeanFactory()));
    }
}
