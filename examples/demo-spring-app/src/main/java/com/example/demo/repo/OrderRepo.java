package com.example.demo.repo;

import org.springframework.stereotype.Repository;

@Repository
public class OrderRepo {

    public void save(String orderId) {
        busy(6);
        if (orderId == null || orderId.trim().isEmpty()) {
            throw new IllegalArgumentException("blank order id");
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
