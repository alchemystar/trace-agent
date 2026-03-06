package com.trace.agent;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class CallTreeCollector {

    private static final ThreadLocal<Deque<CallNode>> STACK =
        new ThreadLocal<Deque<CallNode>>() {
            @Override
            protected Deque<CallNode> initialValue() {
                return new ArrayDeque<CallNode>();
            }
        };

    private static final AtomicLong NODE_ID = new AtomicLong(0L);

    private static volatile TraceExporter exporter;
    private static volatile List<String> includePrefixes = Collections.emptyList();
    private static volatile List<String> excludePrefixes = Collections.emptyList();
    private static volatile Pattern includePattern;
    private static volatile Pattern excludePattern;

    private CallTreeCollector() {
    }

    public static void initialize(TraceExporter traceExporter, AgentConfig config) {
        exporter = traceExporter;
        includePrefixes = config.includePrefixes();
        excludePrefixes = config.excludePrefixes();
        includePattern = compilePattern(config.includeRegex());
        excludePattern = compilePattern(config.excludeRegex());
    }

    public static Object onMethodEnter(String className, String methodName, String descriptor) {
        TraceExporter traceExporter = exporter;
        if (traceExporter == null) {
            return null;
        }
        if (!shouldTrace(className)) {
            return null;
        }

        Thread current = Thread.currentThread();
        long nowNs = System.nanoTime();
        Deque<CallNode> stack = STACK.get();
        CallNode parent = stack.peek();

        long id = NODE_ID.incrementAndGet();
        long parentId = parent == null ? 0L : parent.id();
        CallNode node = new CallNode(
            id,
            parentId,
            current.getId(),
            current.getName(),
            className,
            methodName,
            descriptor,
            nowNs
        );

        if (parent != null) {
            parent.addChild(node);
        }
        stack.push(node);
        return node;
    }

    public static void onMethodExit(Object entered, Throwable throwable) {
        if (!(entered instanceof CallNode)) {
            return;
        }
        CallNode node = (CallNode) entered;

        Deque<CallNode> stack = STACK.get();
        CallNode top = stack.peek();

        if (top != node) {
            stack.remove(node);
            node.finish(throwable, System.nanoTime());
            return;
        }

        stack.pop();
        node.finish(throwable, System.nanoTime());

        if (stack.isEmpty()) {
            STACK.remove();
            String traceKey = node.threadName() + "-" + node.threadId() + "-" + node.startNs();
            TraceTree tree = new TraceTree(traceKey, node.threadId(), node.threadName(), node);
            TraceExporter traceExporter = exporter;
            if (traceExporter != null) {
                traceExporter.submit(tree);
            }
        }
    }

    private static boolean shouldTrace(String className) {
        if (className == null || className.isEmpty()) {
            return false;
        }

        for (String prefix : excludePrefixes) {
            if (className.startsWith(prefix)) {
                return false;
            }
        }

        Pattern localExcludePattern = excludePattern;
        if (localExcludePattern != null && localExcludePattern.matcher(className).matches()) {
            return false;
        }

        boolean includeByPrefix = false;
        for (String prefix : includePrefixes) {
            if (className.startsWith(prefix)) {
                includeByPrefix = true;
                break;
            }
        }

        Pattern localIncludePattern = includePattern;
        boolean includeByRegex = localIncludePattern != null && localIncludePattern.matcher(className).matches();
        boolean hasIncludeRule = !includePrefixes.isEmpty() || localIncludePattern != null;
        if (!hasIncludeRule) {
            return true;
        }
        return includeByPrefix || includeByRegex;
    }

    private static Pattern compilePattern(String regex) {
        if (regex == null || regex.trim().isEmpty()) {
            return null;
        }
        try {
            return Pattern.compile(regex);
        } catch (PatternSyntaxException ignored) {
            return null;
        }
    }
}
