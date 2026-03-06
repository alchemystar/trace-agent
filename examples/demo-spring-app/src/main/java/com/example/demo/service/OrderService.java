package com.example.demo.service;

import com.example.demo.processor.OrderProcessor;
import com.example.demo.repo.OrderRepo;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class OrderService {

    private final AuthService authService;
    private final OrderRepo orderRepo;
    private final PaymentGateway paymentGateway;
    private final List<OrderProcessor> processors;

    public OrderService(
        AuthService authService,
        OrderRepo orderRepo,
        PaymentGateway paymentGateway,
        List<OrderProcessor> processors
    ) {
        this.authService = authService;
        this.orderRepo = orderRepo;
        this.paymentGateway = paymentGateway;
        this.processors = processors;
    }

    public String placeOrder(String orderId) {
        authService.authorize(orderId);
        calculatePrice(orderId);
        lockInventory(orderId);
        orderRepo.save(orderId);
        paymentGateway.chargeWithRetry(orderId);
        runProcessors(orderId);
        notifyResult(orderId);
        return "OK";
    }

    private void runProcessors(String orderId) {
        // Validate a common workflow: iterate processor list and call doWork in order.
        for (OrderProcessor processor : processors) {
            processor.doWork(orderId);
        }
    }

    private void calculatePrice(String orderId) {
        applyDiscount(orderId);
        computeTax(orderId);
    }

    private void applyDiscount(String orderId) {
        busy(4);
    }

    private void computeTax(String orderId) {
        busy(3);
    }

    private void lockInventory(String orderId) {
        busy(5);
    }

    private void notifyResult(String orderId) {
        busy(3);
    }

    private void busy(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
