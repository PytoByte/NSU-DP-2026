package org.example.app.parse;

import org.example.app.model.Person;
import org.example.app.model.PersonRef;
import org.example.app.validate.Validator;

import java.util.*;

final class PeopleResolver {
    private enum Relation {
        PARENT, CHILD, SIBLING, SPOUSE;

        Set<PersonRef> relativesOf(Person person) {
            return switch (this) {
                case PARENT -> person.getParents();
                case CHILD -> person.getChildren();
                case SIBLING -> person.getSiblings();
                case SPOUSE -> spouse(person);
            };
        }

        Relation reverse() {
            return switch (this) {
                case PARENT -> CHILD;
                case CHILD -> PARENT;
                case SIBLING, SPOUSE -> this;
            };
        }
    }

    private final Map<String, Person> peopleById;
    private final Map<String, List<Person>> peopleByName = new HashMap<>();
    private final List<String> warnings;

    PeopleResolver(Map<String, Person> peopleById, List<String> warnings) {
        this.peopleById = peopleById;
        this.warnings = warnings;
        for (Person person : peopleById.values()) {
            if (person.nameKey() != null) {
                peopleByName.computeIfAbsent(person.nameKey(), k -> new ArrayList<>()).add(person);
            }
        }
    }

    void resolve(List<Person> pending) {
        List<Person> ambiguous = mergeUniqueNames(pending);
        mergeAmbiguousNames(ambiguous);
        resolveReferences();
        checkUnresolvedFragments(ambiguous);
    }

    private List<Person> mergeUniqueNames(List<Person> pending) {
        List<Person> ambiguous = new ArrayList<>();
        for (Person fragment : pending) {
            List<Person> candidates = peopleByName.get(fragment.nameKey());
            if (candidates == null) {
                warnings.add("WARN UNATTRIBUTED_FRAGMENT name=" + fragment.nameKey());
            } else if (candidates.size() == 1) {
                candidates.get(0).merge(fragment);
            } else {
                ambiguous.add(fragment);
            }
        }
        return ambiguous;
    }

    private void mergeAmbiguousNames(List<Person> ambiguous) {
        // Match a whole round against the same snapshot, independent of input order.
        while (!ambiguous.isEmpty()) {
            Map<Person, Person> matches = new LinkedHashMap<>();
            for (Person fragment : ambiguous) {
                Person candidate = findCandidate(fragment);
                if (candidate != null) {
                    matches.put(fragment, candidate);
                }
            }
            if (matches.isEmpty()) {
                break;
            }
            matches.forEach((fragment, person) -> person.merge(fragment));
            ambiguous.removeAll(matches.keySet());
        }
    }

    private Person findCandidate(Person fragment) {
        List<Person> possible = new ArrayList<>();
        List<Person> related = new ArrayList<>();
        for (Person candidate : peopleByName.get(fragment.nameKey())) {
            if (!compatible(candidate, fragment)) {
                continue;
            }
            possible.add(candidate);
            if (isRelated(candidate, fragment)) {
                related.add(candidate);
            }
        }
        if (related.size() == 1) {
            return related.get(0);
        }
        return possible.size() == 1 ? possible.get(0) : null;
    }

    private void resolveReferences() {
        for (Person person : peopleById.values()) {
            normalize(person, Relation.PARENT);
            normalize(person, Relation.CHILD);
            normalize(person, Relation.SIBLING);
            if (person.getSpouse() != null) {
                person.mergeSpouse(resolveRef(person, person.getSpouse(), Relation.SPOUSE));
            }
        }
    }

    private void checkUnresolvedFragments(List<Person> ambiguous) {
        for (Person fragment : ambiguous) {
            if (!Validator.isRedundant(fragment, peopleByName.get(fragment.nameKey()))) {
                warnings.add("WARN AMBIGUOUS_FRAGMENT name=" + fragment.nameKey());
            }
        }
    }

    private static Set<PersonRef> spouse(Person person) {
        return person.getSpouse() == null ? Set.of() : Set.of(person.getSpouse());
    }

    private boolean compatible(Person person, Person fragment) {
        return (person.getGender() == null || fragment.getGender() == null || person.getGender() == fragment.getGender())
                && !conflict(person.getChildrenNumbers(), fragment.getChildrenNumbers())
                && !conflict(person.getSiblingsNumbers(), fragment.getSiblingsNumbers())
                && !containsId(spouse(fragment), person.getId());
    }

    private static boolean conflict(Set<Integer> a, Set<Integer> b) {
        return !a.isEmpty() && !b.isEmpty() && Collections.disjoint(a, b);
    }

    private boolean isRelated(Person person, Person fragment) {
        Person partner = fragment.getSpouse() == null ? null : peopleById.get(knownId(fragment.getSpouse()));
        if (partner != null) {
            for (PersonRef child : person.getChildren()) {
                String id = knownId(child);
                if (id != null && containsId(partner.getChildren(), id)) {
                    return true;
                }
            }
        }
        for (Relation relation : Relation.values()) {
            if (hasFamilyConnection(person, fragment, relation)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasFamilyConnection(Person person, Person fragment, Relation relation) {
        Set<PersonRef> direct = relation.relativesOf(person);
        for (PersonRef ref : relation.relativesOf(fragment)) {
            for (PersonRef existing : direct) {
                if (existing.key().equals(ref.key())) {
                    return true;
                }
            }
            Person relative = peopleById.get(knownId(ref));
            if (relative != null && hasReverseLink(relative, relation, person)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasReverseLink(Person relative, Relation relation, Person owner) {
        return containsId(relation.reverse().relativesOf(relative), owner.getId());
    }

    private String knownId(PersonRef ref) {
        if (ref.id() != null) {
            return ref.id();
        }
        List<Person> matches = peopleByName.getOrDefault(ref.key(), List.of());
        return matches.size() == 1 ? matches.get(0).getId() : null;
    }

    private boolean containsId(Set<PersonRef> relatives, String id) {
        for (PersonRef relative : relatives) {
            if (id.equals(knownId(relative))) {
                return true;
            }
        }
        return false;
    }

    private void normalize(Person owner, Relation relation) {
        Set<PersonRef> relatives = relation.relativesOf(owner);
        Map<String, PersonRef> unique = new LinkedHashMap<>();
        for (PersonRef raw : relatives) {
            PersonRef ref = resolveRef(owner, raw, relation);
            unique.merge(ref.key(), ref, (a, b) -> a.gender() == null ? b : a);
        }
        relatives.clear();
        relatives.addAll(unique.values());
    }

    private PersonRef resolveRef(Person owner, PersonRef ref, Relation relation) {
        Person target = peopleById.get(knownId(ref));
        if (target == null && ref.id() == null) {
            target = findRelative(owner, ref, relation);
        }
        if (target == null) {
            warnings.add("WARN UNRESOLVED_REFERENCE id=" + owner.getId() + " ref=" + ref.key());
            return ref;
        }
        target.mergeGender(ref.gender());
        return new PersonRef(target.getId(), null, ref.gender());
    }

    private Person findRelative(Person owner, PersonRef ref, Relation relation) {
        List<Person> possible = new ArrayList<>();
        for (Person candidate : peopleByName.getOrDefault(ref.key(), List.of())) {
            if (candidate == owner) {
                continue;
            }
            if (ref.gender() != null && candidate.getGender() != null && ref.gender() != candidate.getGender()) {
                continue;
            }
            possible.add(candidate);
        }
        if (possible.size() > 1) {
            possible.removeIf(candidate -> !hasReverseLink(candidate, relation, owner));
        }
        return possible.size() == 1 ? possible.get(0) : null;
    }
}
