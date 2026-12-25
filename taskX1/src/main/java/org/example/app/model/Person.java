package org.example.app.model;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public record Person(String id, String firstName, String familyName, Gender gender,
                     String spouseId, Set<String> parentIds, Set<String> childIds, Set<String> siblingIds) {
    public Person(RawPerson raw) {
        this(raw.getId(), raw.getFirstName(), raw.getFamilyName(), raw.getGender(), raw.getSpouseId(),
                raw.getParentsById().keySet(), raw.getChildrenById().keySet(), raw.getSiblingsById().keySet());
    }

    public Person {
        parentIds = copy(parentIds);
        childIds = copy(childIds);
        siblingIds = copy(siblingIds);
    }

    private static Set<String> copy(Set<String> ids) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(ids));
    }
}
