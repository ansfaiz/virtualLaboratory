package com.virtualLaboratory.execution.adapter.jdoodle;

import com.virtualLaboratory.execution.ExecutionRequest;
import com.virtualLaboratory.execution.UnsupportedExecutionLanguageException;

import java.util.Locale;
import java.util.Map;

/**
 * Maps VLS provider-independent {@link ExecutionRequest} language metadata
 * to JDoodle {@code language} and {@code versionIndex} pairs without relying
 * on legacy {@code judge0LanguageId}.
 */
public class JdoodleLanguageMapper {

    private static final Map<String, String> NAME_ALIASES = Map.ofEntries(
        Map.entry("java", "java"),
        Map.entry("python", "python"),
        Map.entry("python3", "python"),
        Map.entry("python 3", "python"),
        Map.entry("c++", "cpp"),
        Map.entry("cpp", "cpp"),
        Map.entry("c", "c"),
        Map.entry("javascript", "javascript"),
        Map.entry("js", "javascript"),
        Map.entry("node", "javascript"),
        Map.entry("nodejs", "javascript"),
        Map.entry("node.js", "javascript")
    );

    private static final Map<String, String> EXTENSION_ALIASES = Map.of(
        "java", "java",
        "py", "python",
        "cpp", "cpp",
        "cc", "cpp",
        "cxx", "cpp",
        "c", "c",
        "js", "javascript",
        "mjs", "javascript"
    );

    private final JdoodleProperties properties;

    public JdoodleLanguageMapper(JdoodleProperties properties) {
        this.properties = properties;
    }

    public JdoodleProperties.LanguageSpec resolve(ExecutionRequest request) {
        if (request == null) {
            throw new UnsupportedExecutionLanguageException("Execution request must not be null");
        }

        if (request.languageId() != null && properties.getLanguageIds() != null) {
            JdoodleProperties.LanguageSpec byId = properties.getLanguageIds().get(request.languageId());
            if (isValidSpec(byId)) {
                return byId;
            }
        }

        Map<String, JdoodleProperties.LanguageSpec> configured = properties.getLanguages();
        if (configured != null) {
            String normalizedNameKey = normalizeName(request.languageName());
            if (normalizedNameKey != null) {
                JdoodleProperties.LanguageSpec byName = findCaseInsensitive(configured, normalizedNameKey);
                if (isValidSpec(byName)) {
                    return byName;
                }
            }

            String normalizedExtKey = normalizeExtension(request.fileExtension());
            if (normalizedExtKey != null) {
                JdoodleProperties.LanguageSpec byExt = findCaseInsensitive(configured, normalizedExtKey);
                if (isValidSpec(byExt)) {
                    return byExt;
                }
            }
        }

        String label = request.languageName() != null && !request.languageName().isBlank()
            ? request.languageName().trim()
            : "id=" + request.languageId();
        throw new UnsupportedExecutionLanguageException(
            "Language '" + label + "' is not supported by the JDoodle execution provider"
        );
    }

    private static JdoodleProperties.LanguageSpec findCaseInsensitive(
            Map<String, JdoodleProperties.LanguageSpec> configured, String key) {
        JdoodleProperties.LanguageSpec direct = configured.get(key);
        if (direct != null) {
            return direct;
        }
        for (Map.Entry<String, JdoodleProperties.LanguageSpec> entry : configured.entrySet()) {
            if (entry.getKey() != null && entry.getKey().trim().toLowerCase(Locale.ROOT).equals(key)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static String normalizeName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return null;
        }
        String key = rawName.trim().toLowerCase(Locale.ROOT);
        return NAME_ALIASES.getOrDefault(key, key);
    }

    private static String normalizeExtension(String rawExtension) {
        if (rawExtension == null || rawExtension.isBlank()) {
            return null;
        }
        String ext = rawExtension.trim().toLowerCase(Locale.ROOT);
        while (ext.startsWith(".")) {
            ext = ext.substring(1);
        }
        if (ext.isEmpty()) {
            return null;
        }
        return EXTENSION_ALIASES.getOrDefault(ext, ext);
    }

    private static boolean isValidSpec(JdoodleProperties.LanguageSpec spec) {
        return spec != null
            && spec.getLanguage() != null && !spec.getLanguage().isBlank()
            && spec.getVersionIndex() != null && !spec.getVersionIndex().isBlank();
    }
}
