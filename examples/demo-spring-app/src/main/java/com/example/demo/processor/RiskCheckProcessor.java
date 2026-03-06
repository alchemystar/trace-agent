package com.example.demo.processor;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class RiskCheckProcessor implements OrderProcessor {

    @Override
    public void doWork(String orderId) {
        checkBlacklist(orderId);
        checkOrderAmount(orderId);
    }

    private void checkBlacklist(String orderId) {
        busy(2);
    }

    private void checkOrderAmount(String orderId) {
        busy(2);
    }

    private void busy(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
