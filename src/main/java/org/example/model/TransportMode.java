package org.example.model;

public enum TransportMode {
    AIR,
    TRAIN,
    ANY;

    public static TransportMode fromString(String value) {
        if (value == null || value.isBlank()) {
            return ANY;
        }
        String normalized = value.trim().toUpperCase();
        if ("FLIGHT".equals(normalized) || "PLANE".equals(normalized)) {
            return AIR;
        }
        try {
            return TransportMode.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            return ANY;
        }
    }
}