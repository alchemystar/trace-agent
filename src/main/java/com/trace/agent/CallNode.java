package com.trace.agent;

import java.util.ArrayList;
import java.util.List;

final class CallNode {
    private final long id;
    private final long parentId;
    private final long threadId;
    private final String threadName;
    private final String className;
    private final String methodName;
    private final String descriptor;
    private final long startNs;
    private final List<CallNode> children = new ArrayList<CallNode>();

    private long endNs;
    private long costNs;
    private String error;

    CallNode(
        long id,
        long parentId,
        long threadId,
        String threadName,
        String className,
        String methodName,
        String descriptor,
        long startNs
    ) {
        this.id = id;
        this.parentId = parentId;
        this.threadId = threadId;
        this.threadName = threadName;
        this.className = className;
        this.methodName = methodName;
        this.descriptor = descriptor;
        this.startNs = startNs;
    }

    void addChild(CallNode child) {
        children.add(child);
    }

    void finish(Throwable throwable, long endNs) {
        this.endNs = endNs;
        this.costNs = Math.max(0L, endNs - startNs);
        if (throwable != null) {
            this.error = throwable.getClass().getName() + ": " + safeMessage(throwable.getMessage());
        }
    }

    private static String safeMessage(String message) {
        return message == null ? "" : message;
    }

    long id() {
        return id;
    }

    long parentId() {
        return parentId;
    }

    long threadId() {
        return threadId;
    }

    String threadName() {
        return threadName;
    }

    String className() {
        return className;
    }

    String methodName() {
        return methodName;
    }

    String descriptor() {
        return descriptor;
    }

    long startNs() {
        return startNs;
    }

    long endNs() {
        return endNs;
    }

    long costNs() {
        return costNs;
    }

    String error() {
        return error;
    }

    List<CallNode> children() {
        return children;
    }

    String methodDisplay() {
        return className + "." + methodName;
    }
}
