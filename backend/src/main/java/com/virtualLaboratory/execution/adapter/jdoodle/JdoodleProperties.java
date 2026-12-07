package com.virtualLaboratory.execution.adapter.jdoodle;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Configuration properties for the JDoodle execution adapter.
 * Credentials are injected strictly from backend environment variables.
 */
@ConfigurationProperties(prefix = "app.jdoodle")
public class JdoodleProperties {

    private String baseUrl = "https://api.jdoodle.com/v1";
    private String clientId = "";
    private String clientSecret = "";
    private Map<String, LanguageSpec> languages = defaultLanguages();
    private Map<Long, LanguageSpec> languageIds = new HashMap<>();

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public String getClientSecret() {
        return clientSecret;
    }

    public void setClientSecret(String clientSecret) {
        this.clientSecret = clientSecret;
    }

    public Map<String, LanguageSpec> getLanguages() {
        return languages;
    }

    public void setLanguages(Map<String, LanguageSpec> languages) {
        this.languages = languages != null ? languages : new LinkedHashMap<>();
    }

    public Map<Long, LanguageSpec> getLanguageIds() {
        return languageIds;
    }

    public void setLanguageIds(Map<Long, LanguageSpec> languageIds) {
        this.languageIds = languageIds != null ? languageIds : new HashMap<>();
    }

    private static Map<String, LanguageSpec> defaultLanguages() {
        Map<String, LanguageSpec> defaults = new LinkedHashMap<>();
        defaults.put("java", new LanguageSpec("java", "5"));
        defaults.put("python", new LanguageSpec("python3", "5"));
        defaults.put("cpp", new LanguageSpec("cpp", "6"));
        defaults.put("c", new LanguageSpec("c", "6"));
        defaults.put("javascript", new LanguageSpec("nodejs", "5"));
        return defaults;
    }

    public static class LanguageSpec {
        private String language;
        private String versionIndex;

        public LanguageSpec() {
        }

        public LanguageSpec(String language, String versionIndex) {
            this.language = language;
            this.versionIndex = versionIndex;
        }

        public String getLanguage() {
            return language;
        }

        public void setLanguage(String language) {
            this.language = language;
        }

        public String getVersionIndex() {
            return versionIndex;
        }

        public void setVersionIndex(String versionIndex) {
            this.versionIndex = versionIndex;
        }
    }
}
