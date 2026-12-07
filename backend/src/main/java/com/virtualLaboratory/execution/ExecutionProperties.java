package com.virtualLaboratory.execution;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Provider-independent configuration properties for the code execution layer.
 */
@ConfigurationProperties(prefix = "app.execution")
public class ExecutionProperties {

    /**
     * Active execution provider identifier (e.g., "none", "jdoodle", "sandbox").
     */
    private String provider = "none";

    /**
     * Maximum allowed source code length in characters.
     */
    private int maxCodeLength = 65536;

    /**
     * Maximum allowed standard input length in characters.
     */
    private int maxStdinLength = 16384;

    /**
     * Execution timeout budget in milliseconds.
     */
    private long timeoutMs = 10000L;

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public int getMaxCodeLength() {
        return maxCodeLength;
    }

    public void setMaxCodeLength(int maxCodeLength) {
        this.maxCodeLength = maxCodeLength;
    }

    public int getMaxStdinLength() {
        return maxStdinLength;
    }

    public void setMaxStdinLength(int maxStdinLength) {
        this.maxStdinLength = maxStdinLength;
    }

    public long getTimeoutMs() {
        return timeoutMs;
    }

    public void setTimeoutMs(long timeoutMs) {
        this.timeoutMs = timeoutMs;
    }
}
