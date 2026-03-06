# Demo Spring Boot App

Run with agent:

```bash
cd /Users/lizhuyang/code/trace-agent
mvn -q -DskipTests package
mvn -q -f examples/demo-spring-app/pom.xml -DskipTests package
java -javaagent:/Users/lizhuyang/code/trace-agent/target/callchain-agent-1.0.0-all.jar='includeRegex=com\\.example\\.demo\\..*;exclude=java.,javax.,jdk.,sun.,com.sun.,org.springframework.,org.apache.;output=/tmp/callchain-tree.jsonl;format=tree' -jar examples/demo-spring-app/target/demo-spring-app-1.0.0.jar
```

Trigger:

```bash
curl 'http://127.0.0.1:18080/api/order/submit?orderId=order-100'
```

Expected tree (human-readable, from app stdout when `format=tree`):

```text
[trace=...] com.example.demo.controller.OrderController.submit ...ms
`-- com.example.demo.service.OrderService.placeOrder ...ms
    |-- com.example.demo.service.PaymentGateway.chargeWithRetry ...ms
    |-- com.example.demo.processor.RiskCheckProcessor.doWork ...ms
    |-- com.example.demo.processor.PromotionProcessor.doWork ...ms
    `-- com.example.demo.processor.AuditProcessor.doWork ...ms
```
