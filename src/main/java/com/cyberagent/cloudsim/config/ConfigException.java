package com.cyberagent.cloudsim.config;

/** Raised when a configuration file is missing, malformed, or violates a mandatory rule. */
public class ConfigException extends RuntimeException {
    public ConfigException(final String message) {
        super(message);
    }

    public ConfigException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
