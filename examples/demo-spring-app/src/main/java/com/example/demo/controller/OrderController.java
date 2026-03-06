package com.example.demo.controller;

import com.example.demo.service.OrderService;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/api/order/submit")
    public Map<String, Object> submit(@RequestParam(defaultValue = "order-100") String orderId) {
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("orderId", orderId);
        result.put("status", orderService.placeOrder(orderId));
        return result;
    }
}
