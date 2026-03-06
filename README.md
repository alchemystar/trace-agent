# JVM Dynamic Instrumentation Call-Chain Agent (Tree Mode)

This repository provides a Java Agent (Byte Buddy) for continuous call-chain collection in test environments.
It builds per-thread trees with parent-child method relations and emits JSON tree lines and/or console trees.

## Build

```bash
mvn -q -DskipTests package
```

Output jar:

`target/callchain-agent-1.0.0.jar`

## Dynamic Attach (No `durationSec`)

```bash
# 1) Locate JVM
jcmd | grep your-service

# 2) Attach agent and keep collecting
jcmd <pid> JVMTI.agent_load /opt/agent/callchain-agent-1.0.0.jar='includeRegex=com\\.yourapp\\.(controller|service|repo)\\..*;exclude=java.,javax.,sun.;output=/tmp/callchain-tree.jsonl;format=tree'
```

## Agent Args

- `include`: comma-separated class prefixes to instrument
- `includeRegex`: Java regex for class names to instrument, e.g. `com\\.yourapp\\.(service|controller)\\..*`
- `exclude`: comma-separated class prefixes to ignore
- `excludeRegex`: Java regex for class names to ignore
- `output`: JSONL output path (default `/tmp/callchain-tree.jsonl`)
- `format`: `json` | `console` | `tree` (default `tree`)
- `minRootCostMs`: keep only root trees above this latency
- `errorsOnly`: `true/false`, keep only trees that contain exception nodes
- `rollMb`: output file rotation threshold in MB (default `128`)

Notes:
- JVM bootstrap classes are ignored by default.
- Third-party jar classes are ignored by default (e.g. `BOOT-INF/lib`, `.m2`, `.gradle`, and common `/lib/*.jar` locations).

## Data Model

Each root completion emits one tree:

```json
{
  "traceKey": "http-nio-8080-exec-2-88-1728391",
  "threadId": 88,
  "threadName": "http-nio-8080-exec-2",
  "root": {
    "id": 1,
    "parentId": 0,
    "method": "com.yourapp.controller.OrderController.submitOrder",
    "costMs": 42.3,
    "error": null,
    "children": []
  }
}
```

## Local Demo

```bash
javac -d demo/out demo/src/CallChainTreeDemo.java
java -cp demo/out CallChainTreeDemo
```

The demo prints a multi-level call tree with auth, order placement, and payment retry/exception branch.
