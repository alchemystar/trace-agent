package com.example.demo.processor;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(2)
public class PromotionProcessor implements OrderProcessor {

    @Override
    public void doWork(String orderId) {
        loadPromotion(orderId);
        applyPromotion(orderId);
    }

    private void loadPromotion(String orderId) {
        busy(2);
    }

    private void applyPromotion(String orderId) {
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
