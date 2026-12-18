package org.example.app.validate;

import org.example.app.model.Person;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class Validator {
    private final Map<String, Person> people;
    private final List<String> initialWarnings;
    private final int declaredCount;
    private final int fragmentCount;

    public Validator(Map<String, Person> people,
                     List<String> initialWarnings,
                     int declaredCount,
                     int fragmentCount) {
        this.people = people;
        this.initialWarnings = initialWarnings;
        this.declaredCount = declaredCount;
        this.fragmentCount = fragmentCount;
    }

    // A counter needs no assignment if it agrees with every namesake.
    public static boolean isRedundant(Person fragment, List<Person> candidates) {
        if (fragment.getGender() != null || fragment.getSpouse() != null
                || !fragment.getParents().isEmpty() || !fragment.getChildren().isEmpty()
                || !fragment.getSiblings().isEmpty()) {
            return false;
        }
        for (Person candidate : candidates) {
            for (int count : fragment.getChildrenNumbers()) {
                if (count != candidate.getChildren().size()) {
                    return false;
                }
            }
            for (int count : fragment.getSiblingsNumbers()) {
                if (count != candidate.getSiblings().size()) {
                    return false;
                }
            }
        }
        return true;
    }

    public List<String> validate() {
        List<String> warnings = new ArrayList<>(initialWarnings);
        int realPeople = people.size();
        if (declaredCount >= 0 && declaredCount != realPeople) {
            warnings.add("WARN ROOT_COUNT expected=" + declaredCount + " actual=" + realPeople);
        }

        for (Person p : people.values()) {
            String pid = p.getId();
            int actualChildren = p.getChildren().size();
            for (Integer expected : p.getChildrenNumbers()) {
                if (expected != actualChildren) {
                    warnings.add("WARN CHILDREN_NUMBER id=" + pid
                            + " expected=" + expected + " actual=" + actualChildren);
                }
            }

            int actualSiblings = p.getSiblings().size();
            for (Integer expected : p.getSiblingsNumbers()) {
                if (expected != actualSiblings) {
                    warnings.add("WARN SIBLINGS_NUMBER id=" + pid
                            + " expected=" + expected + " actual=" + actualSiblings);
                }
            }
        }

        warnings.sort(Comparator.naturalOrder());
        return warnings;
    }

    public void printWarnings() {
        List<String> warnings = validate();
        System.out.println("SUMMARY people=" + people.size()
                + " fragments=" + fragmentCount
                + " warnings=" + warnings.size());
        for (String warning : warnings) {
            System.out.println(warning);
        }
    }

}
