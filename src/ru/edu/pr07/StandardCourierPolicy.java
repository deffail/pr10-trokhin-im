package ru.edu.pr07;

public class StandardCourierPolicy implements DeliveryPolicy {
    @Override
    public boolean supports(DeliveryRequest request) {
        return request.type() == DeliveryType.STANDARD && request.weightKg() <= 20.0;
    }

    @Override
    public double calculateCost(DeliveryRequest request) {
        return Math.max(500.0, request.distanceKm() * 50.0);
    }
}
