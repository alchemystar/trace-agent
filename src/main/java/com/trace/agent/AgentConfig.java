package com.trace.agent;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class AgentConfig {

    private static final List<String> DEFAULT_EXCLUDES = Arrays.asList(
        "java.",
        "javax.",
        "jdk.",
        "sun.",
        "com.sun.",
        "net.bytebuddy.",
        "org.slf4j.",
        "com.trace.agent."
    );

    private final List<String> includePrefixes;
    private final List<String> excludePrefixes;
    private final String includeRegex;
    private final String excludeRegex;
    private final Path outputPath;
    private final OutputFormat outputFormat;
    private final long minRootCostMs;
    private final boolean errorsOnly;
    private final long rollSizeBytes;

    private AgentConfig(
        List<String> includePrefixes,
        List<String> excludePrefixes,
        String includeRegex,
        String excludeRegex,
        Path outputPath,
        OutputFormat outputFormat,
        long minRootCostMs,
        boolean errorsOnly,
        long rollSizeBytes
    ) {
        this.includePrefixes = includePrefixes;
        this.excludePrefixes = excludePrefixes;
        this.includeRegex = includeRegex;
        this.excludeRegex = excludeRegex;
        this.outputPath = outputPath;
        this.outputFormat = outputFormat;
        this.minRootCostMs = minRootCostMs;
        this.errorsOnly = errorsOnly;
        this.rollSizeBytes = rollSizeBytes;
    }

    static AgentConfig fromArgs(String rawArgs) {
        Map<String, String> options = parseOptions(rawArgs);

        List<String> includes = normalizeList(options.get("include"));
        String includeRegex = normalizeRegex(options.get("includeRegex"));
        String excludeRegex = normalizeRegex(options.get("excludeRegex"));
        if (includes.isEmpty() && includeRegex == null) {
            includes = Collections.singletonList("com.yourapp.");
        }

        List<String> excludes = new ArrayList<>(DEFAULT_EXCLUDES);
        excludes.addAll(normalizeList(options.get("exclude")));

        Path output = Paths.get(options.getOrDefault("output", "/tmp/callchain-tree.jsonl")).toAbsolutePath();
        OutputFormat format = OutputFormat.from(options.get("format"));
        long minRootCostMs = parseLong(options.get("minRootCostMs"), 0L);
        boolean errorsOnly = parseBoolean(options.get("errorsOnly"), false);
        long rollMb = parseLong(options.get("rollMb"), 128L);
        long rollBytes = Math.max(1L, rollMb) * 1024L * 1024L;

        return new AgentConfig(
            Collections.unmodifiableList(includes),
            Collections.unmodifiableList(excludes),
            includeRegex,
            excludeRegex,
            output,
            format,
            minRootCostMs,
            errorsOnly,
            rollBytes
        );
    }

    List<String> includePrefixes() {
        return includePrefixes;
    }

    List<String> excludePrefixes() {
        return excludePrefixes;
    }

    String includeRegex() {
        return includeRegex;
    }

    String excludeRegex() {
        return excludeRegex;
    }

    Path outputPath() {
        return outputPath;
    }

    OutputFormat outputFormat() {
        return outputFormat;
    }

    long minRootCostMs() {
        return minRootCostMs;
    }

    boolean errorsOnly() {
        return errorsOnly;
    }

    long rollSizeBytes() {
        return rollSizeBytes;
    }

    private static Map<String, String> parseOptions(String rawArgs) {
        Map<String, String> options = new LinkedHashMap<String, String>();
        if (rawArgs == null || rawArgs.trim().isEmpty()) {
            return options;
        }

        String[] parts = rawArgs.split(";");
        for (String part : parts) {
            String token = part.trim();
            if (token.isEmpty()) {
                continue;
            }
            int idx = token.indexOf('=');
            if (idx <= 0 || idx >= token.length() - 1) {
                continue;
            }
            String key = token.substring(0, idx).trim();
            String value = token.substring(idx + 1).trim();
            if (!key.isEmpty() && !value.isEmpty()) {
                options.put(key, value);
            }
        }
        return options;
    }

    private static List<String> normalizeList(String value) {
        if (value == null || value.trim().isEmpty()) {
            return new ArrayList<String>();
        }

        List<String> prefixes = new ArrayList<String>();
        for (String token : value.split(",")) {
            String normalized = token.trim().replace('/', '.');
            if (!normalized.isEmpty()) {
                prefixes.add(normalized);
            }
        }
        return prefixes;
    }

    private static String normalizeRegex(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private static long parseLong(String value, long defaultValue) {
        if (value == null || value.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    private static boolean parseBoolean(String value, boolean defaultValue) {
        if (value == null || value.trim().isEmpty()) {
            return defaultValue;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return "true".equals(normalized) || "1".equals(normalized) || "yes".equals(normalized);
    }
}
