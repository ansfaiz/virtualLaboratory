package com.virtualLaboratory.config;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

/**
 * Fails fast before DataSource/Flyway initialization when the opt-in "migration"
 * profile is activated without explicit, isolated MIGRATION_DB_* configuration.
 */
@Configuration
@Profile("migration")
public class MigrationSafetyValidator implements BeanFactoryPostProcessor, EnvironmentAware {

    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        if (environment == null) {
            throw new IllegalStateException("MigrationSafetyValidator requires Spring Environment");
        }
        String migrationUrl = environment.getProperty("MIGRATION_DB_URL");
        String migrationUser = environment.getProperty("MIGRATION_DB_USERNAME");
        String migrationPass = environment.getProperty("MIGRATION_DB_PASSWORD");
        if (!StringUtils.hasText(migrationUrl) || !StringUtils.hasText(migrationUser) || migrationPass == null) {
            throw new IllegalStateException(
                "Opt-in migration profile requires non-blank MIGRATION_DB_URL, MIGRATION_DB_USERNAME, and defined MIGRATION_DB_PASSWORD (never falls back to DB_URL)"
            );
        }
        boolean baselineOnMigrate = Boolean.parseBoolean(
            environment.getProperty("spring.flyway.baseline-on-migrate", "false")
        );
        if (baselineOnMigrate) {
            throw new IllegalStateException("spring.flyway.baseline-on-migrate must remain false for Stage 1 clean-slate migrations");
        }
        String legacyUrl = environment.getProperty("DB_URL");
        if (StringUtils.hasText(legacyUrl) && legacyUrl.trim().equals(migrationUrl.trim())) {
            throw new IllegalStateException("MIGRATION_DB_URL must point to an isolated target schema, not DB_URL");
        }
    }
}
