package com.trace.agent;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

final class TraceExporter implements AutoCloseable {

    private static final DateTimeFormatter ROLL_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final AgentConfig config;
    private final BlockingQueue<TraceTree> queue = new LinkedBlockingQueue<TraceTree>(8192);
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final Thread worker;

    private BufferedWriter writer;
    private long writtenBytes;
    private int rollIndex;

    TraceExporter(AgentConfig config) {
        this.config = config;
        this.worker = new Thread(new Runnable() {
            @Override
            public void run() {
                drainLoop();
            }
        }, "callchain-tree-exporter");
        this.worker.setDaemon(true);
    }

    void start() {
        if (running.compareAndSet(false, true)) {
            worker.start();
        }
    }

    void submit(TraceTree tree) {
        if (tree == null || !shouldKeep(tree)) {
            return;
        }

        if (!queue.offer(tree)) {
            queue.poll();
            queue.offer(tree);
        }
    }

    @Override
    public void close() {
        running.set(false);
        worker.interrupt();
        try {
            worker.join(3000L);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        closeWriterQuietly();
    }

    private void drainLoop() {
        while (running.get() || !queue.isEmpty()) {
            try {
                TraceTree tree = queue.poll(500, TimeUnit.MILLISECONDS);
                if (tree == null) {
                    continue;
                }
                export(tree);
            } catch (InterruptedException ignored) {
                if (!running.get() && queue.isEmpty()) {
                    break;
                }
            } catch (Throwable t) {
                System.err.println("[callchain-agent] export failed: " + t.getMessage());
            }
        }
    }

    private void export(TraceTree tree) throws IOException {
        if (config.outputFormat().emitsJson()) {
            writeJsonLine(toJson(tree));
        }
        if (config.outputFormat().emitsConsole()) {
            System.out.print(toConsoleTree(tree));
        }
    }

    private boolean shouldKeep(TraceTree tree) {
        CallNode root = tree.root();
        double costMs = nanosToMillis(root.costNs());
        if (costMs < config.minRootCostMs()) {
            return false;
        }
        return !config.errorsOnly() || containsError(root);
    }

    private boolean containsError(CallNode node) {
        if (node.error() != null) {
            return true;
        }
        for (CallNode child : node.children()) {
            if (containsError(child)) {
                return true;
            }
        }
        return false;
    }

    private void writeJsonLine(String line) throws IOException {
        byte[] payload = (line + "\n").getBytes(StandardCharsets.UTF_8);
        rotateIfNeeded(payload.length);
        ensureWriter();
        writer.write(line);
        writer.newLine();
        writer.flush();
        writtenBytes += payload.length;
    }

    private void ensureWriter() throws IOException {
        if (writer != null) {
            return;
        }

        Path output = config.outputPath();
        Path parent = output.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        writer = Files.newBufferedWriter(
            output,
            StandardCharsets.UTF_8,
            StandardOpenOption.CREATE,
            StandardOpenOption.APPEND,
            StandardOpenOption.WRITE
        );
        writtenBytes = Files.exists(output) ? Files.size(output) : 0L;
    }

    private void rotateIfNeeded(int incomingBytes) throws IOException {
        if (writer == null) {
            return;
        }

        if ((writtenBytes + incomingBytes) <= config.rollSizeBytes()) {
            return;
        }

        closeWriterQuietly();

        Path output = config.outputPath();
        if (Files.exists(output)) {
            String suffix = ROLL_TIME.format(LocalDateTime.now()) + "." + (rollIndex++);
            Path rolled = output.resolveSibling(output.getFileName().toString() + "." + suffix);
            Files.move(output, rolled, StandardCopyOption.REPLACE_EXISTING);
        }

        writer = null;
        writtenBytes = 0L;
    }

    private void closeWriterQuietly() {
        if (writer == null) {
            return;
        }
        try {
            writer.close();
        } catch (IOException ignored) {
        } finally {
            writer = null;
        }
    }

    private String toJson(TraceTree tree) {
        StringBuilder sb = new StringBuilder(1024);
        sb.append('{');
        appendJsonField(sb, "traceKey", tree.traceKey());
        sb.append(',');
        appendJsonNumber(sb, "threadId", tree.threadId());
        sb.append(',');
        appendJsonField(sb, "threadName", tree.threadName());
        sb.append(',');
        sb.append("\"root\":");
        appendJsonNode(sb, tree.root());
        sb.append('}');
        return sb.toString();
    }

    private void appendJsonNode(StringBuilder sb, CallNode node) {
        sb.append('{');
        appendJsonNumber(sb, "id", node.id());
        sb.append(',');
        appendJsonNumber(sb, "parentId", node.parentId());
        sb.append(',');
        appendJsonField(sb, "method", node.methodDisplay());
        sb.append(',');
        appendJsonField(sb, "descriptor", node.descriptor());
        sb.append(',');
        appendJsonNumber(sb, "startNs", node.startNs());
        sb.append(',');
        appendJsonNumber(sb, "endNs", node.endNs());
        sb.append(',');
        appendJsonNumber(sb, "costNs", node.costNs());
        sb.append(',');
        appendJsonDecimal(sb, "costMs", nanosToMillis(node.costNs()));
        sb.append(',');
        appendJsonNullableField(sb, "error", node.error());
        sb.append(',');
        sb.append("\"children\":[");
        List<CallNode> children = node.children();
        for (int i = 0; i < children.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            appendJsonNode(sb, children.get(i));
        }
        sb.append(']');
        sb.append('}');
    }

    private void appendJsonField(StringBuilder sb, String key, String value) {
        sb.append('"').append(escapeJson(key)).append('"').append(':');
        sb.append('"').append(escapeJson(value)).append('"');
    }

    private void appendJsonNullableField(StringBuilder sb, String key, String value) {
        sb.append('"').append(escapeJson(key)).append('"').append(':');
        if (value == null) {
            sb.append("null");
        } else {
            sb.append('"').append(escapeJson(value)).append('"');
        }
    }

    private void appendJsonNumber(StringBuilder sb, String key, long value) {
        sb.append('"').append(escapeJson(key)).append('"').append(':').append(value);
    }

    private void appendJsonDecimal(StringBuilder sb, String key, double value) {
        sb.append('"').append(escapeJson(key)).append('"').append(':');
        sb.append(String.format(Locale.ROOT, "%.3f", value));
    }

    private String escapeJson(String text) {
        if (text == null) {
            return "";
        }

        StringBuilder escaped = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '\\':
                    escaped.append("\\\\");
                    break;
                case '"':
                    escaped.append("\\\"");
                    break;
                case '\n':
                    escaped.append("\\n");
                    break;
                case '\r':
                    escaped.append("\\r");
                    break;
                case '\t':
                    escaped.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        escaped.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        escaped.append(c);
                    }
            }
        }
        return escaped.toString();
    }

    private String toConsoleTree(TraceTree tree) {
        StringBuilder sb = new StringBuilder(512);
        CallNode root = tree.root();
        sb.append("[trace=").append(tree.traceKey())
            .append(" tid=").append(tree.threadId())
            .append(" tname=").append(tree.threadName())
            .append("] ")
            .append(root.methodDisplay())
            .append(' ')
            .append(formatMs(root.costNs()))
            .append("ms");
        if (root.error() != null) {
            sb.append(" [ERR: ").append(root.error()).append(']');
        }
        sb.append('\n');

        List<CallNode> children = root.children();
        for (int i = 0; i < children.size(); i++) {
            appendConsoleNode(sb, children.get(i), "", i == children.size() - 1);
        }

        return sb.toString();
    }

    private void appendConsoleNode(StringBuilder sb, CallNode node, String prefix, boolean last) {
        sb.append(prefix).append(last ? "`-- " : "|-- ")
            .append(node.methodDisplay())
            .append(' ')
            .append(formatMs(node.costNs()))
            .append("ms");

        if (node.error() != null) {
            sb.append(" [ERR: ").append(node.error()).append(']');
        }
        sb.append('\n');

        List<CallNode> children = node.children();
        String childPrefix = prefix + (last ? "    " : "|   ");
        for (int i = 0; i < children.size(); i++) {
            appendConsoleNode(sb, children.get(i), childPrefix, i == children.size() - 1);
        }
    }

    private static String formatMs(long costNs) {
        return String.format(Locale.ROOT, "%.3f", nanosToMillis(costNs));
    }

    private static double nanosToMillis(long nanos) {
        return nanos / 1_000_000.0d;
    }
}
