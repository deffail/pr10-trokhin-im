package ru.edu.pr07;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public class SelfCheck {
    private static final int BASE_CHECKS = 18;
    private static final int VARIANT_CHECKS = 4;
    private static final String CSV_HEADER = "type;distanceKm;weightKg;orderAmount;expected";
    private static final String UNSUPPORTED = "Unsupported delivery";
    private static final String WEIGHT_SKIP = "SKIP:weight exceeds limit";

    public static void main(String[] args) {
        DeliveryPolicyFactory factory = new DeliveryPolicyFactory();
        DeliveryService service = new DeliveryService(factory);

        if (args.length == 1 && args[0].equals("--interactive")) {
            runInteractive(service);
            return;
        }
        if (args.length != 0) {
            System.err.println("Usage: SelfCheck [--interactive]");
            System.exit(1);
        }

        int unitPassed = runUnitChecks(factory, service);
        boolean dataPassed = runCsvChecks(service);
        if (unitPassed != BASE_CHECKS + VARIANT_CHECKS || !dataPassed) {
            System.exit(1);
        }
    }

    private static int runUnitChecks(DeliveryPolicyFactory factory, DeliveryService service) {
        DeliveryPolicy standard = factory.get(DeliveryType.STANDARD);
        DeliveryPolicy express = factory.get(DeliveryType.EXPRESS);
        DeliveryPolicy pickup = factory.get(DeliveryType.PICKUP);

        DeliveryRequest standardOrder = new DeliveryRequest(DeliveryType.STANDARD, 12, 4.5, 12000);
        DeliveryRequest standardTooHeavy = new DeliveryRequest(DeliveryType.STANDARD, 10, 25, 5000);
        DeliveryRequest expressOrder = new DeliveryRequest(DeliveryType.EXPRESS, 5, 1.2, 4000);
        DeliveryRequest pickupOrder = new DeliveryRequest(DeliveryType.PICKUP, 0, 30, 8000);

        int passed = 0;
        for (int number = 1; number <= BASE_CHECKS + VARIANT_CHECKS; number++) {
            try {
                String name = switch (number) {
                    // R5: pickup supports any request and is free.
                    case 1 -> verify("Pickup supports any request", pickup.supports(standardOrder));
                    case 2 -> verify("Pickup cost is zero", closeTo(pickup.calculateCost(pickupOrder), 0));
                    // R6: standard delivery checks type and weight, then applies the minimum fare.
                    case 3 -> verify("Standard supports 15 kg",
                            standard.supports(new DeliveryRequest(DeliveryType.STANDARD, 12, 15, 12000)));
                    case 4 -> verify("Standard rejects express type", !standard.supports(expressOrder));
                    case 5 -> verify("Standard rejects 25 kg", !standard.supports(standardTooHeavy));
                    case 6 -> verify("Standard cost at 12 km", closeTo(standard.calculateCost(standardOrder), 600));
                    case 7 -> verify("Standard minimum at 5 km", closeTo(
                            standard.calculateCost(new DeliveryRequest(DeliveryType.STANDARD, 5, 1, 500)), 500));
                    // R7: express delivery checks weight and includes insurance in both fare cases.
                    case 8 -> verify("Express supports 5 kg",
                            express.supports(new DeliveryRequest(DeliveryType.EXPRESS, 20, 5, 10000)));
                    case 9 -> verify("Express rejects 15 kg",
                            !express.supports(new DeliveryRequest(DeliveryType.EXPRESS, 5, 15, 3000)));
                    case 10 -> verify("Express cost at 5 km", closeTo(express.calculateCost(expressOrder), 540));
                    case 11 -> verify("Express cost at 20 km", closeTo(
                            express.calculateCost(new DeliveryRequest(DeliveryType.EXPRESS, 20, 5, 10000)), 2100));
                    // R1 and R4: the factory returns the right implementation of the shared interface.
                    case 12 -> verify("Factory returns StandardCourierPolicy", standard instanceof StandardCourierPolicy);
                    case 13 -> verify("Factory returns ExpressPolicy", express instanceof ExpressPolicy);
                    case 14 -> verify("Factory returns PickupPolicy", pickup instanceof PickupPolicy);
                    // R2, R3 and R8: the service delegates calculation or rejects an unsupported request.
                    case 15 -> verify("Service calculates standard", closeTo(service.calculate(standardOrder), 600));
                    case 16 -> verify("Service rejects overweight order", rejects(service, standardTooHeavy));
                    case 17 -> verify("Service calculates pickup", closeTo(service.calculate(pickupOrder), 0));
                    case 18 -> verify("Service calculates express", closeTo(service.calculate(expressOrder), 540));
                    // Variant 23A: below and above the updated 500-ruble minimum.
                    case 19 -> verify("23A Express minimum at 2 km", closeTo(
                            express.calculateCost(new DeliveryRequest(DeliveryType.EXPRESS, 2, 1, 2000)), 520));
                    case 20 -> verify("23A Express distance fare at 7 km", closeTo(
                            express.calculateCost(new DeliveryRequest(DeliveryType.EXPRESS, 7, 1, 3000)), 730));
                    // Variant 23B: compare all types and skip the unsupported ones.
                    case 21 -> verify("23B Express wins at 12 km",
                            service.addExpensiveType(service, standardOrder) == DeliveryType.EXPRESS);
                    case 22 -> verify("23B Only pickup supports 25 kg",
                            service.addExpensiveType(service, standardTooHeavy) == DeliveryType.PICKUP);
                    default -> throw new IllegalStateException("Unknown check " + number);
                };
                System.out.printf("PASS unit/%02d %s%n", number, name);
                passed++;
            } catch (RuntimeException exception) {
                System.out.printf("FAIL unit/%02d %s%n", number, exception.getMessage());
            }
        }
        System.out.printf("Unit: %d/%d PASS%n", passed, BASE_CHECKS + VARIANT_CHECKS);
        return passed;
    }

    private static String verify(String name, boolean success) {
        if (!success) {
            throw new IllegalStateException(name);
        }
        return name;
    }

    private static boolean closeTo(double actual, double expected) {
        return Math.abs(actual - expected) < 0.001;
    }

    private static boolean rejects(DeliveryService service, DeliveryRequest request) {
        try {
            service.calculate(request);
            return false;
        } catch (IllegalArgumentException exception) {
            return UNSUPPORTED.equals(exception.getMessage());
        }
    }

    private static boolean runCsvChecks(DeliveryService service) {
        int checked = 0;
        int passed = 0;
        try (BufferedReader reader = Files.newBufferedReader(Path.of("data", "sample.csv"), StandardCharsets.UTF_8)) {
            if (!CSV_HEADER.equals(reader.readLine())) {
                throw new IllegalArgumentException("invalid CSV header");
            }

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                checked++;
                try {
                    String result = checkCsvRow(service, line);
                    System.out.printf("PASS data/%02d %s%n", checked, result);
                    passed++;
                } catch (IllegalArgumentException exception) {
                    System.out.printf("FAIL data/%02d: %s%n", checked, exception.getMessage());
                }
            }
        } catch (IOException | IllegalArgumentException exception) {
            System.out.println("FAIL data: " + exception.getMessage());
            return false;
        }
        System.out.printf("Data: %d/%d PASS%n", passed, checked);
        return checked > 0 && passed == checked;
    }

    private static String checkCsvRow(DeliveryService service, String line) {
        String[] fields = line.split(";", -1);
        if (fields.length != 5) {
            throw new IllegalArgumentException("expected 5 columns");
        }
        for (String field : fields) {
            if (field.isEmpty() || !field.equals(field.strip())) {
                throw new IllegalArgumentException("empty field or surrounding whitespace");
            }
        }

        DeliveryRequest request = parseRequest(fields);
        String expected = fields[4];
        double cost;
        try {
            cost = service.calculate(request);
        } catch (IllegalArgumentException exception) {
            if (UNSUPPORTED.equals(exception.getMessage()) && expected.equals(WEIGHT_SKIP)) {
                return WEIGHT_SKIP;
            }
            throw exception;
        }
        if (!expected.startsWith("OK:cost=") || !closeTo(cost, Double.parseDouble(expected.substring(8)))) {
            throw new IllegalArgumentException("expected " + expected + ", got OK:cost=" + cost);
        }
        return "OK:cost=" + cost;
    }

    private static void runInteractive(DeliveryService service) {
        System.out.println("Enter: type distanceKm weightKg orderAmount (or exit)");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.strip();
                if (line.isEmpty() || line.equalsIgnoreCase("exit")) {
                    return;
                }

                try {
                    String[] fields = line.split("\\s+");
                    if (fields.length != 4) {
                        throw new IllegalArgumentException("expected type, distance, weight and order amount");
                    }
                    double cost = service.calculate(parseRequest(fields));
                    System.out.printf(Locale.ROOT, "Cost: %.2f RUB%n", cost);
                } catch (IllegalArgumentException exception) {
                    System.out.println("Error: " + exception.getMessage());
                }
            }
        } catch (IOException exception) {
            System.err.println("Error reading input: " + exception.getMessage());
            System.exit(1);
        }
    }

    private static DeliveryRequest parseRequest(String[] fields) {
        DeliveryType type = DeliveryType.valueOf(fields[0]);
        double distance = Double.parseDouble(fields[1]);
        double weight = Double.parseDouble(fields[2]);
        double amount = Double.parseDouble(fields[3]);

        if (!Double.isFinite(distance) || distance < 0
                || !Double.isFinite(weight) || weight <= 0
                || !Double.isFinite(amount) || amount < 0) {
            throw new IllegalArgumentException("distance and order amount must be >= 0, weight must be > 0");
        }
        return new DeliveryRequest(type, distance, weight, amount);
    }
}
