package org.example.app.model;

public enum Gender {
    MALE,
    FEMALE;

    public static Gender parse(String raw) {
        if (raw == null) {
            return null;
        }
        String v = raw.trim();
        if (v.isEmpty()) {
            return null;
        }
        return switch (v.toLowerCase()) {
            case "m", "male" -> MALE;
            case "f", "female" -> FEMALE;
            default -> throw new IllegalArgumentException("Unknown gender: " + raw);
        };
    }

    public String xmlValue() {
        return switch (this) {
            case MALE -> "male";
            case FEMALE -> "female";
        };
    }
}
