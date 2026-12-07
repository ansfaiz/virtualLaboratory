package com.virtualLaboratory.execution;

import com.virtualLaboratory.execution.adapter.UnavailableExecutionProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Enables provider-independent code execution configuration properties and
 * registers a fallback unavailable provider when no concrete adapter is active.
 */
@Configuration
@EnableConfigurationProperties(ExecutionProperties.class)
public class ExecutionConfig {

    @Bean
    @ConditionalOnMissingBean(CodeExecutionProvider.class)
    public CodeExecutionProvider unavailableExecutionProvider(ExecutionProperties properties) {
        return new UnavailableExecutionProvider(properties);
    }
}
