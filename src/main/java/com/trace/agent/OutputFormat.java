package com.trace.agent;

import java.util.Locale;

enum OutputFormat {
    JSON,
    CONSOLE,
    TREE;

    static OutputFormat from(String value) {
        if (value == null || value.trim().isEmpty()) {
            return TREE;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if ("JSON".equals(normalized)) {
            return JSON;
        }
        if ("CONSOLE".equals(normalized)) {
            return CONSOLE;
        }
        return TREE;
    }

    boolean emitsJson() {
        return this == JSON || this == TREE;
    }

    boolean emitsConsole() {
        return this == CONSOLE || this == TREE;
    }
}
