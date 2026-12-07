package com.virtualLaboratory.execution.adapter.jdoodle;

import com.virtualLaboratory.execution.ExecutionProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Spring configuration for the JDoodle execution adapter.
 * Activated only when {@code app.execution.provider=jdoodle}.
 */
@Configuration
@ConditionalOnProperty(name = "app.execution.provider", havingValue = "jdoodle")
@EnableConfigurationProperties(JdoodleProperties.class)
public class JdoodleConfig {

    @Bean
    @ConditionalOnMissingBean
    public JdoodleLanguageMapper jdoodleLanguageMapper(JdoodleProperties jdoodleProperties) {
        return new JdoodleLanguageMapper(jdoodleProperties);
    }

    @Bean
    @ConditionalOnMissingBean(name = "jdoodleRestClient")
    public RestClient jdoodleRestClient(RestClient.Builder builder,
                                        JdoodleProperties jdoodleProperties,
                                        ExecutionProperties executionProperties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        int timeoutMs = (int) Math.min(Integer.MAX_VALUE, Math.max(1000L, executionProperties.getTimeoutMs()));
        requestFactory.setConnectTimeout(timeoutMs);
        requestFactory.setReadTimeout(timeoutMs);

        return builder
            .baseUrl(jdoodleProperties.getBaseUrl())
            .requestFactory(requestFactory)
            .build();
    }
}
