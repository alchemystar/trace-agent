package com.trace.agent;

import java.net.URL;
import java.security.CodeSource;
import java.security.ProtectionDomain;
import java.util.Locale;

final class ClassSourceFilter {

    private ClassSourceFilter() {
    }

    static boolean shouldIgnore(ClassLoader classLoader, ProtectionDomain protectionDomain) {
        if (classLoader == null) {
            return true;
        }

        String location = location(protectionDomain);
        if (location == null) {
            return false;
        }

        String normalized = normalize(location);
        if (normalized.startsWith("jrt:")) {
            return true;
        }
        if (normalized.contains("/boot-inf/lib/")) {
            return true;
        }
        if (normalized.contains("/.m2/") || normalized.contains("/.gradle/")) {
            return true;
        }
        if (normalized.contains("!/lib/")) {
            return true;
        }
        if (normalized.contains("/target/dependency/")) {
            return true;
        }
        return false;
    }

    private static String location(ProtectionDomain protectionDomain) {
        if (protectionDomain == null) {
            return null;
        }
        CodeSource codeSource = protectionDomain.getCodeSource();
        if (codeSource == null) {
            return null;
        }
        URL url = codeSource.getLocation();
        return url == null ? null : url.toString();
    }

    private static String normalize(String location) {
        return location.replace('\\', '/').toLowerCase(Locale.ROOT);
    }
}
