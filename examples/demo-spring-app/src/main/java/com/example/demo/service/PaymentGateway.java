package com.example.demo.service;

import org.springframework.stereotype.Component;

@Component
public class PaymentGateway {

    public void chargeWithRetry(String orderId) {
        try {
            charge(orderId, 1);
        } catch (RuntimeException ex) {
            charge(orderId, 2);
        }
    }

    private void charge(String orderId, int attempt) {
        busy(7);
        if (attempt == 1) {
            throw new RuntimeException("gateway timeout");
        }
    }

    private void busy(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
