package org.example.app.validate;

import org.example.app.model.RawPerson;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class Validator {
    private Validator() {
    }

    public static List<String> validate(Collection<RawPerson> people, int declaredCount) {
        List<String> messages = new ArrayList<>();
        if (declaredCount >= 0 && declaredCount != people.size()) {
            messages.add("Число людей по XML - " + declaredCount + ", найдено - " + people.size());
        }
        for (RawPerson person : people) {
            check(messages, person.getId(), "детей", person.getChildrenNumbers(), person.getChildrenById().size());
            check(messages, person.getId(), "братьев и сестёр", person.getSiblingsNumbers(), person.getSiblingsById().size());
        }
        return messages;
    }

    private static void check(List<String> messages, String id, String group, Collection<Integer> counts, int actual) {
        for (int expected : counts) {
            if (expected != actual) {
                messages.add("У " + id + " число " + group + " по XML - " + expected + ", найдено - " + actual);
            }
        }
    }
}
