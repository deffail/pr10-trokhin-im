package ru.edu.pr07;

public class DeliveryService {
    private final DeliveryPolicyFactory factory;

    public DeliveryService(DeliveryPolicyFactory factory) {
        this.factory = factory;
    }

    public double calculate(DeliveryRequest request) {
        DeliveryPolicy policy = factory.get(request.type());
        if (!policy.supports(request)) {
            throw new IllegalArgumentException("Unsupported delivery");
        }
        return policy.calculateCost(request);
    }

    public DeliveryType addExpensiveType(DeliveryService service, DeliveryRequest request) {
        DeliveryType mostExpensiveType = null;
        double highestCost = Double.NEGATIVE_INFINITY;

        for (DeliveryType type : DeliveryType.values()) {
            DeliveryRequest candidate = new DeliveryRequest(
                    type, request.distanceKm(), request.weightKg(), request.orderAmount());
            DeliveryPolicy policy = service.factory.get(type);
            if (policy.supports(candidate)) {
                double cost = policy.calculateCost(candidate);
                if (cost > highestCost) {
                    highestCost = cost;
                    mostExpensiveType = type;
                }
            }
        }
        return mostExpensiveType;
    }
}
