package com.trace.agent;

final class TraceTree {
    private final String traceKey;
    private final long threadId;
    private final String threadName;
    private final CallNode root;

    TraceTree(String traceKey, long threadId, String threadName, CallNode root) {
        this.traceKey = traceKey;
        this.threadId = threadId;
        this.threadName = threadName;
        this.root = root;
    }

    String traceKey() {
        return traceKey;
    }

    long threadId() {
        return threadId;
    }

    String threadName() {
        return threadName;
    }

    CallNode root() {
        return root;
    }
}
