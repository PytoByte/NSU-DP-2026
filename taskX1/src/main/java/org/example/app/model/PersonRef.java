package org.example.app.model;

import java.util.Locale;

public record PersonRef(String id, String name, Gender gender) {
    public static PersonRef of(String value, Gender gender) {
        if (value == null) {
            return null;
        }
        return value.matches("P\\d+") ? new PersonRef(value, null, gender)
                : new PersonRef(null, value, gender);
    }

    public String key() {
        return id != null ? id : name.toLowerCase(Locale.ROOT);
    }
}
