package com.trace.agent;

import java.lang.instrument.Instrumentation;
import java.net.URL;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.jar.JarFile;

import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;
import net.bytebuddy.matcher.ElementMatchers;

public class CallChainAgent {

    private static final AtomicBoolean INSTALLED = new AtomicBoolean(false);

    public static void premain(String agentArgs, Instrumentation instrumentation) {
        install(agentArgs, instrumentation);
    }

    public static void agentmain(String agentArgs, Instrumentation instrumentation) {
        install(agentArgs, instrumentation);
    }

    private static void install(String agentArgs, Instrumentation instrumentation) {
        if (!INSTALLED.compareAndSet(false, true)) {
            System.err.println("[callchain-agent] agent already installed");
            return;
        }

        AgentConfig config = AgentConfig.fromArgs(agentArgs);
        appendAgentJarToSystemLoader(instrumentation);
        TraceExporter exporter = new TraceExporter(config);
        exporter.start();
        CallTreeCollector.initialize(exporter, config);

        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            @Override
            public void run() {
                exporter.close();
            }
        }, "callchain-agent-shutdown"));

        ElementMatcher.Junction<? super TypeDescription> typeMatcher =
            buildTypeMatcher(config.includePrefixes(), config.includeRegex());
        ElementMatcher.Junction<? super TypeDescription> ignoreMatcher = buildIgnoreMatcher(config.excludePrefixes());
        if (config.excludeRegex() != null) {
            ignoreMatcher = ignoreMatcher.or(ElementMatchers.nameMatches(config.excludeRegex()));
        }

        AgentBuilder agentBuilder = new AgentBuilder.Default()
            .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
            .with(new AgentBuilder.InitializationStrategy.SelfInjection.Eager())
            .with(AgentBuilder.Listener.StreamWriting.toSystemError().withErrorsOnly())
            .ignore(ignoreMatcher)
            .type(typeMatcher)
            .transform(
                new AgentBuilder.Transformer.ForAdvice()
                    .include(CallChainAgent.class.getClassLoader())
                    .advice(
                        ElementMatchers.isMethod()
                            .and(ElementMatchers.not(ElementMatchers.isAbstract()))
                            .and(ElementMatchers.not(ElementMatchers.isNative()))
                            .and(ElementMatchers.not(ElementMatchers.isSynthetic()))
                            .and(ElementMatchers.not(ElementMatchers.nameStartsWith("lambda$"))),
                        MethodAdvice.class.getName()
                    )
            );

        agentBuilder.installOn(instrumentation);

        System.err.println(
            "[callchain-agent] installed with include=" + config.includePrefixes()
                + ", includeRegex=" + config.includeRegex()
                + ", exclude=" + config.excludePrefixes()
                + ", excludeRegex=" + config.excludeRegex()
                + ", output=" + config.outputPath()
                + ", format=" + config.outputFormat()
        );
    }

    private static ElementMatcher.Junction<? super TypeDescription> buildTypeMatcher(
        List<String> includes,
        String includeRegex
    ) {
        ElementMatcher.Junction<? super TypeDescription> matcher = ElementMatchers.none();
        for (String prefix : includes) {
            matcher = matcher.or(ElementMatchers.nameStartsWith(prefix));
        }
        if (includeRegex != null && !includeRegex.trim().isEmpty()) {
            matcher = matcher.or(ElementMatchers.nameMatches(includeRegex));
        }
        return matcher;
    }

    private static ElementMatcher.Junction<? super TypeDescription> buildIgnoreMatcher(List<String> excludes) {
        ElementMatcher.Junction<? super TypeDescription> matcher = ElementMatchers.none();
        for (String prefix : excludes) {
            matcher = matcher.or(ElementMatchers.nameStartsWith(prefix));
        }

        return matcher
            .or(ElementMatchers.isSynthetic())
            .or(ElementMatchers.nameContains("$$Lambda$"));
    }

    private static void appendAgentJarToSystemLoader(Instrumentation instrumentation) {
        try {
            URL location = CallChainAgent.class.getProtectionDomain().getCodeSource().getLocation();
            if (location == null) {
                return;
            }
            JarFile systemJar = new JarFile(Paths.get(location.toURI()).toFile());
            instrumentation.appendToSystemClassLoaderSearch(systemJar);
        } catch (Exception ex) {
            System.err.println("[callchain-agent] append system classloader search failed: " + ex.getMessage());
        }
    }
}
