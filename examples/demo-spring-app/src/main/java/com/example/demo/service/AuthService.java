package com.example.demo.service;

import org.springframework.stereotype.Service;

@Service
public class AuthService {

    public void authorize(String orderId) {
        parseToken(orderId);
        verifySignature(orderId);
        loadPermissions(orderId);
    }

    private void parseToken(String orderId) {
        busy(3);
        if (orderId == null) {
            throw new IllegalArgumentException("missing order id");
        }
    }

    private void verifySignature(String orderId) {
        busy(2);
    }

    private void loadPermissions(String orderId) {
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
