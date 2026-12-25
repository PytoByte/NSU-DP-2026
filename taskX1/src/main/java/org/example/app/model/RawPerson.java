package org.example.app.model;

import java.util.*;

public final class RawPerson {
    private String id;
    private String firstName;
    private String familyName;
    private Gender gender;
    private String spouseId;
    private String spouseName;
    private Gender spouseGender;
    private final Map<String, Gender> parentsById = new LinkedHashMap<>();
    private final Map<String, Gender> parentsByName = new LinkedHashMap<>();
    private final Map<String, Gender> childrenById = new LinkedHashMap<>();
    private final Map<String, Gender> childrenByName = new LinkedHashMap<>();
    private final Map<String, Gender> siblingsById = new LinkedHashMap<>();
    private final Map<String, Gender> siblingsByName = new LinkedHashMap<>();
    private final Set<Integer> childrenNumbers = new LinkedHashSet<>();
    private final Set<Integer> siblingsNumbers = new LinkedHashSet<>();

    public String fullName() {
        if (firstName == null || familyName == null) {
            return null;
        }
        return (firstName + " " + familyName).toLowerCase(Locale.ROOT);
    }

    public void merge(RawPerson other) {
        if (id == null) {
            id = other.id;
        }
        if (firstName == null) {
            firstName = other.firstName;
        }
        if (familyName == null) {
            familyName = other.familyName;
        }
        if (gender == null) {
            gender = other.gender;
        }
        if (spouseId == null) {
            spouseId = other.spouseId;
        }
        if (spouseName == null) {
            spouseName = other.spouseName;
        }
        if (spouseGender == null) {
            spouseGender = other.spouseGender;
        }
        other.parentsById.forEach(parentsById::putIfAbsent);
        other.parentsByName.forEach(parentsByName::putIfAbsent);
        other.childrenById.forEach(childrenById::putIfAbsent);
        other.childrenByName.forEach(childrenByName::putIfAbsent);
        other.siblingsById.forEach(siblingsById::putIfAbsent);
        other.siblingsByName.forEach(siblingsByName::putIfAbsent);
        childrenNumbers.addAll(other.childrenNumbers);
        siblingsNumbers.addAll(other.siblingsNumbers);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getFamilyName() {
        return familyName;
    }

    public void setFamilyName(String familyName) {
        this.familyName = familyName;
    }

    public Gender getGender() {
        return gender;
    }

    public void setGender(Gender gender) {
        this.gender = gender;
    }

    public String getSpouseId() {
        return spouseId;
    }

    public void setSpouseId(String spouseId) {
        this.spouseId = spouseId;
    }

    public String getSpouseName() {
        return spouseName;
    }

    public void setSpouseName(String spouseName) {
        this.spouseName = spouseName;
    }

    public Gender getSpouseGender() {
        return spouseGender;
    }

    public void setSpouseGender(Gender spouseGender) {
        this.spouseGender = spouseGender;
    }

    public Map<String, Gender> getParentsById() {
        return parentsById;
    }

    public void addParentId(String id, Gender gender) {
        if (id != null) {
            parentsById.putIfAbsent(id, gender);
        }
    }

    public Map<String, Gender> getParentsByName() {
        return parentsByName;
    }

    public void addParentName(String name, Gender gender) {
        if (name != null) {
            parentsByName.putIfAbsent(name, gender);
        }
    }

    public Map<String, Gender> getChildrenById() {
        return childrenById;
    }

    public void addChildId(String id, Gender gender) {
        if (id != null) {
            childrenById.putIfAbsent(id, gender);
        }
    }

    public Map<String, Gender> getChildrenByName() {
        return childrenByName;
    }

    public void addChildName(String name, Gender gender) {
        if (name != null) {
            childrenByName.putIfAbsent(name, gender);
        }
    }

    public Map<String, Gender> getSiblingsById() {
        return siblingsById;
    }

    public void addSiblingId(String id, Gender gender) {
        if (id != null) {
            siblingsById.putIfAbsent(id, gender);
        }
    }

    public Map<String, Gender> getSiblingsByName() {
        return siblingsByName;
    }

    public void addSiblingName(String name, Gender gender) {
        if (name != null) {
            siblingsByName.putIfAbsent(name, gender);
        }
    }

    public Set<Integer> getChildrenNumbers() {
        return childrenNumbers;
    }

    public void addChildrenNumber(int number) {
        childrenNumbers.add(number);
    }

    public Set<Integer> getSiblingsNumbers() {
        return siblingsNumbers;
    }

    public void addSiblingsNumber(int number) {
        siblingsNumbers.add(number);
    }

    public boolean containsAllDetailsOf(RawPerson other) {
        String name = fullName();
        if (name == null || !name.equals(other.fullName())) {
            return false;
        }
        return containsValue(gender, other.gender)
                && containsValue(spouseId, other.spouseId)
                && containsValue(spouseName, other.spouseName)
                && containsValue(spouseGender, other.spouseGender)
                && childrenNumbers.containsAll(other.childrenNumbers)
                && siblingsNumbers.containsAll(other.siblingsNumbers)
                && containsMap(parentsById, other.parentsById)
                && containsMap(parentsByName, other.parentsByName)
                && containsMap(childrenById, other.childrenById)
                && containsMap(childrenByName, other.childrenByName)
                && containsMap(siblingsById, other.siblingsById)
                && containsMap(siblingsByName, other.siblingsByName);
    }

    private static boolean containsValue(Object current, Object other) {
        return other == null || other.equals(current);
    }

    private static boolean containsMap(Map<String, Gender> current, Map<String, Gender> other) {
        return current.entrySet().containsAll(other.entrySet());
    }

    @Override
    public String toString() {
        StringJoiner result = new StringJoiner(", ", "RawPerson{", "}");
        append(result, "id", id);
        append(result, "firstName", firstName);
        append(result, "familyName", familyName);
        append(result, "gender", gender);
        append(result, "spouseId", spouseId);
        append(result, "spouseName", spouseName);
        append(result, "spouseGender", spouseGender);
        append(result, "parentsById", parentsById);
        append(result, "parentsByName", parentsByName);
        append(result, "childrenById", childrenById);
        append(result, "childrenByName", childrenByName);
        append(result, "siblingsById", siblingsById);
        append(result, "siblingsByName", siblingsByName);
        append(result, "childrenNumbers", childrenNumbers);
        append(result, "siblingsNumbers", siblingsNumbers);
        return result.toString();
    }

    private static void append(StringJoiner result, String field, Object value) {
        if (value == null || value instanceof Map<?, ?> map && map.isEmpty()
                || value instanceof Set<?> set && set.isEmpty()) {
            return;
        }
        result.add(field + "=" + value);
    }
}
