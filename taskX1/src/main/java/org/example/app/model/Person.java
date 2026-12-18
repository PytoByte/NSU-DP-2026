package org.example.app.model;

import java.util.LinkedHashSet;
import java.util.Set;

public final class Person {
    private String id;
    private String firstName;
    private String familyName;
    private Gender gender;
    private PersonRef spouse;
    private final Set<PersonRef> parents = new LinkedHashSet<>();
    private final Set<PersonRef> children = new LinkedHashSet<>();
    private final Set<PersonRef> siblings = new LinkedHashSet<>();
    private final Set<Integer> childrenNumbers = new LinkedHashSet<>();
    private final Set<Integer> siblingsNumbers = new LinkedHashSet<>();

    public Person(String id) {
        this.id = normalize(id);
    }

    public void mergeId(String value) {
        String v = normalize(value);
        if (v != null && id == null) {
            id = v;
        }
    }

    public void mergeFirstName(String value) {
        String v = normalize(value);
        if (v != null && (firstName == null || firstName.length() < v.length())) {
            firstName = v;
        }
    }

    public void mergeFamilyName(String value) {
        String v = normalize(value);
        if (v != null && (familyName == null || familyName.length() < v.length())) {
            familyName = v;
        }
    }

    public void mergeGender(Gender value) {
        if (value != null && gender == null) {
            gender = value;
        }
    }

    public void mergeSpouse(PersonRef ref) {
        if (ref != null && (spouse == null || spouse.id() == null && ref.id() != null)) {
            spouse = ref;
        }
    }

    public void merge(Person other) {
        mergeFirstName(other.firstName);
        mergeFamilyName(other.familyName);
        mergeGender(other.gender);
        mergeSpouse(other.spouse);
        parents.addAll(other.parents);
        children.addAll(other.children);
        siblings.addAll(other.siblings);
        childrenNumbers.addAll(other.childrenNumbers);
        siblingsNumbers.addAll(other.siblingsNumbers);
    }

    public String nameKey() {
        return firstName == null || familyName == null ? null
                : (firstName + " " + familyName).toLowerCase(java.util.Locale.ROOT);
    }

    public String getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getFamilyName() {
        return familyName;
    }

    public Gender getGender() {
        return gender;
    }

    public PersonRef getSpouse() {
        return spouse;
    }

    public Set<PersonRef> getParents() {
        return parents;
    }

    public Set<PersonRef> getChildren() {
        return children;
    }

    public Set<PersonRef> getSiblings() {
        return siblings;
    }

    public Set<Integer> getChildrenNumbers() {
        return childrenNumbers;
    }

    public Set<Integer> getSiblingsNumbers() {
        return siblingsNumbers;
    }

    public static String normalize(String s) {
        if (s == null) {
            return null;
        }
        String v = s.trim().replaceAll("\\s+", " ");
        if (v.isEmpty() || "UNKNOWN".equalsIgnoreCase(v) || "NONE".equalsIgnoreCase(v)) {
            return null;
        }
        return v;
    }
}
