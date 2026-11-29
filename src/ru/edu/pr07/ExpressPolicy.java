package ru.edu.pr07;

public class ExpressPolicy implements DeliveryPolicy {
    @Override
    public boolean supports(DeliveryRequest request) {
        return request.type() == DeliveryType.EXPRESS && request.weightKg() <= 10.0;
    }

    @Override
    public double calculateCost(DeliveryRequest request) {
        return Math.max(500.0, request.distanceKm() * 100.0) + request.orderAmount() * 0.01;
    }
}
