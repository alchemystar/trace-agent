package com.example.demo.processor;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(3)
public class AuditProcessor implements OrderProcessor {

    @Override
    public void doWork(String orderId) {
        recordAuditLog(orderId);
    }

    private void recordAuditLog(String orderId) {
        busy(1);
    }

    private void busy(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
