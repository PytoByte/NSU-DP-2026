package org.example.app.parse;

import org.example.app.model.Gender;
import org.example.app.model.Person;
import org.example.app.model.RawPerson;

import java.util.*;

public final class PeopleResolver {
    private final Map<String, RawPerson> peopleById;
    private final Map<String, List<RawPerson>> peopleByName = new HashMap<>();
    private final List<RawPerson> pending;
    private final List<String> messages = new ArrayList<>();
    private final Set<String> conflicts = new LinkedHashSet<>();

    public PeopleResolver(Map<String, RawPerson> peopleById, List<RawPerson> pending) {
        this.peopleById = peopleById;
        this.pending = pending;
    }

    public void resolve() {
        messages.clear();
        conflicts.clear();
        buildNameIndex();
        boolean changed;
        do {
            changed = restoreReverseRelations();
            changed |= mergeByRelativeIds();
            changed |= mergeByName();
            changed |= resolveRelativeNames();
            changed |= restoreGenders();
        } while (changed);

        messages.addAll(conflicts);
        mergePendingDuplicates();
        checkPending();
        for (RawPerson person : peopleById.values()) {
            reportMissing(person, person.getParentsByName(), person.getParentsById());
            reportMissing(person, person.getChildrenByName(), person.getChildrenById());
            reportMissing(person, person.getSiblingsByName(), person.getSiblingsById());
            if (person.getSpouseName() != null) {
                missing(person, person.getSpouseName());
            }
            if (person.getSpouseId() != null && !peopleById.containsKey(person.getSpouseId())) {
                missing(person, person.getSpouseId());
            }
        }
    }

    // Only compact the final report. Never infer new facts about namesakes.
    private void mergePendingDuplicates() {
        List<RawPerson> unique = new ArrayList<>();
        for (RawPerson person : pending) {
            boolean duplicate = false;
            for (RawPerson existing : unique) {
                if (existing.containsAllDetailsOf(person)) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                unique.removeIf(person::containsAllDetailsOf);
                unique.add(person);
            }
        }
        pending.clear();
        pending.addAll(unique);
    }

    private void checkPending() {
        for (RawPerson fragment : pending) {
            messages.add("Не удалось сопоставить человека: " + fragment);
        }
    }
    /**
     * Построить мапу fullname -> [id1, id2...]
     */
    private void buildNameIndex() {
        peopleByName.clear();
        for (RawPerson person : peopleById.values()) {
            if (person.fullName() != null) {
                peopleByName.computeIfAbsent(person.fullName(), key -> new ArrayList<>()).add(person);
            }
        }
    }

    /**
     * Восстановить id родственников по peopleById
     * P1 child=None & P2 parent=P1 -> P1 child=P2 & P2 parent=P1
     */
    private boolean restoreReverseRelations() {
        boolean changed = false;
        for (RawPerson person : peopleById.values()) {
            String id = person.getId();
            for (String parentId : person.getParentsById().keySet()) {
                RawPerson parent = peopleById.get(parentId);
                if (parent != null && !parent.getChildrenById().containsKey(id)) {
                    parent.addChildId(id, null);
                    changed = true;
                }
            }
            for (String childId : person.getChildrenById().keySet()) {
                RawPerson child = peopleById.get(childId);
                if (child != null && !child.getParentsById().containsKey(id)) {
                    child.addParentId(id, null);
                    changed = true;
                }
            }
            for (String siblingId : person.getSiblingsById().keySet()) {
                RawPerson sibling = peopleById.get(siblingId);
                if (sibling != null && !sibling.getSiblingsById().containsKey(id)) {
                    sibling.addSiblingId(id, null);
                    changed = true;
                }
            }
            RawPerson spouse = peopleById.get(person.getSpouseId());
            if (spouse != null && spouse.getSpouseId() == null) {
                spouse.setSpouseId(id);
                changed = true;
            } else if (spouse != null && !id.equals(spouse.getSpouseId())) {
                conflicts.add("Противоречивые данные о супругах " + id + " и " + spouse.getId());
            }
        }
        return changed;
    }

    /**
     * Мердж RawPerson имеющего id с pending, с поиском по родственникам родственника
     * pending relatives ids -> parents reverse relatives ids -> RawPersons with ids
     * Если много совпадений = скип
     * Смерджить pending & RawPerson with id
     * e.t.c.
     */
    private boolean mergeByRelativeIds() {
        Map<RawPerson, RawPerson> matches = new LinkedHashMap<>();
        for (RawPerson fragment : pending) {
            Set<String> ids = new LinkedHashSet<>();
            for (String id : fragment.getParentsById().keySet()) {
                RawPerson parent = peopleById.get(id);
                if (parent != null) {
                    ids.addAll(parent.getChildrenById().keySet());
                }
            }
            for (String id : fragment.getChildrenById().keySet()) {
                RawPerson child = peopleById.get(id);
                if (child != null) {
                    ids.addAll(child.getParentsById().keySet());
                }
            }
            for (String id : fragment.getSiblingsById().keySet()) {
                RawPerson sibling = peopleById.get(id);
                if (sibling != null) {
                    ids.addAll(sibling.getSiblingsById().keySet());
                }
            }
            RawPerson spouse = peopleById.get(fragment.getSpouseId());
            if (spouse != null) {
                if (spouse.getSpouseId() != null) {
                    ids.add(spouse.getSpouseId());
                }
                for (String id : spouse.getChildrenById().keySet()) {
                    RawPerson child = peopleById.get(id);
                    if (child != null) {
                        ids.addAll(child.getParentsById().keySet());
                    }
                }
            }
            List<RawPerson> candidates = new ArrayList<>();
            for (String id : ids) {
                RawPerson candidate = peopleById.get(id);
                if (candidate != null && compatible(candidate, fragment)) {
                    candidates.add(candidate);
                }
            }
            if (candidates.size() == 1) {
                matches.put(fragment, candidates.get(0));
            }
        }
        return applyMatches(matches);
    }

    /**
     * Найти единственное совладение по имени из pending и peopleByName и смерджить
     * Если много совпадений = скип
     */
    private boolean mergeByName() {
        Map<RawPerson, RawPerson> matches = new LinkedHashMap<>();
        for (RawPerson fragment : pending) {
            RawPerson candidate = findCandidate(fragment);
            if (candidate != null) {
                matches.put(fragment, candidate);
            }
        }
        return applyMatches(matches);
    }

    // Decide the entire batch before merging, so earlier fragments cannot bias later matches.
    private boolean applyMatches(Map<RawPerson, RawPerson> matches) {
        if (matches.isEmpty()) {
            return false;
        }
        matches.forEach((fragment, candidate) -> candidate.merge(fragment));
        pending.removeAll(matches.keySet());
        buildNameIndex();
        return true;
    }

    /**
     * Найти единственного кандидата по имени из peopleByName
     */
    private RawPerson findCandidate(RawPerson fragment) {
        RawPerson match = null;
        for (RawPerson candidate : peopleByName.getOrDefault(fragment.fullName(), List.of())) {
            if (compatible(candidate, fragment)) {
                if (match != null) {
                    return null;
                }
                match = candidate;
            }
        }
        return match;
    }

    private boolean compatible(RawPerson candidate, RawPerson fragment) {
        String id = candidate.getId();
        return agrees(candidate.getFirstName(), fragment.getFirstName())
                && agrees(candidate.getFamilyName(), fragment.getFamilyName())
                && agrees(candidate.getGender(), fragment.getGender())
                && agrees(candidate.getSpouseId(), fragment.getSpouseId())
                && !id.equals(fragment.getSpouseId())
                && !fragment.getParentsById().containsKey(id)
                && !fragment.getChildrenById().containsKey(id)
                && !fragment.getSiblingsById().containsKey(id)
                && !conflict(candidate.getChildrenNumbers(), fragment.getChildrenNumbers())
                && !conflict(candidate.getSiblingsNumbers(), fragment.getSiblingsNumbers());
    }

    private static boolean agrees(Object first, Object second) {
        return first == null || second == null || first.equals(second);
    }

    private static boolean conflict(Set<Integer> first, Set<Integer> second) {
        return !first.isEmpty() && !second.isEmpty() && Collections.disjoint(first, second);
    }

    /**
     *
     */
    private boolean resolveRelativeNames() {
        boolean changed = false;
        for (RawPerson person : peopleById.values()) {
            changed |= resolveRelativeNames(person);
        }
        // A named relative can supply the ID needed for the next matching round.
        for (RawPerson fragment : pending) {
            changed |= resolveRelativeNames(fragment);
        }
        return changed;
    }

    private boolean resolveRelativeNames(RawPerson person) {
        boolean changed = false;
        changed |= resolveNames(person, person.getParentsByName(), person.getParentsById());
        changed |= resolveNames(person, person.getChildrenByName(), person.getChildrenById());
        changed |= resolveNames(person, person.getSiblingsByName(), person.getSiblingsById());
        if (person.getSpouseName() != null) {
            Set<String> known = person.getSpouseId() == null ? Set.of() : Set.of(person.getSpouseId());
            String id = findRelative(person, person.getSpouseName(), person.getSpouseGender(), known);
            if (id != null && agrees(id, person.getSpouseId())) {
                person.setSpouseId(id);
                person.setSpouseName(null);
                changed = true;
            }
        }
        return changed;
    }

    private boolean resolveNames(RawPerson person, Map<String, Gender> names, Map<String, Gender> ids) {
        boolean changed = false;
        var iterator = names.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            String id = findRelative(person, entry.getKey(), entry.getValue(), ids.keySet());
            if (id != null) {
                ids.putIfAbsent(id, entry.getValue());
                iterator.remove();
                changed = true;
            }
        }
        return changed;
    }

    private String findRelative(RawPerson owner, String name, Gender gender, Set<String> knownIds) {
        List<String> candidates = new ArrayList<>();
        for (RawPerson person : peopleByName.getOrDefault(name.toLowerCase(Locale.ROOT), List.of())) {
            if (person != owner && agrees(person.getGender(), gender)) {
                candidates.add(person.getId());
            }
        }
        if (candidates.size() > 1) {
            candidates.retainAll(knownIds);
        }
        return candidates.size() == 1 ? candidates.get(0) : null;
    }

    private boolean restoreGenders() {
        boolean changed = false;
        for (RawPerson person : peopleById.values()) {
            changed |= restoreGender(person.getSpouseId(), person.getSpouseGender());
            changed |= restoreGenders(person.getParentsById());
            changed |= restoreGenders(person.getChildrenById());
            changed |= restoreGenders(person.getSiblingsById());
        }
        return changed;
    }

    private boolean restoreGenders(Map<String, Gender> relatives) {
        boolean changed = false;
        for (var entry : relatives.entrySet()) {
            changed |= restoreGender(entry.getKey(), entry.getValue());
        }
        return changed;
    }

    private boolean restoreGender(String id, Gender gender) {
        if (gender == null || id == null) {
            return false;
        }
        RawPerson person = peopleById.get(id);
        if (person == null) {
            return false;
        }
        if (person.getGender() == null) {
            person.setGender(gender);
            return true;
        }
        if (person.getGender() != gender) {
            conflicts.add("Противоречивые сведения о поле " + id);
        }
        return false;
    }

    private void reportMissing(RawPerson person, Map<String, Gender> names, Map<String, Gender> ids) {
        for (String name : names.keySet()) {
            missing(person, name);
        }
        for (String id : ids.keySet()) {
            if (!peopleById.containsKey(id)) {
                missing(person, id);
            }
        }
    }

    private void missing(RawPerson person, String relative) {
        messages.add("У " + person.getId() + " не найден родственник " + relative);
    }

    public List<String> getMessages() {
        return messages;
    }

    public Map<String, Person> createPeople() {
        Map<String, Person> result = new LinkedHashMap<>();
        peopleById.forEach((id, raw) -> result.put(id, new Person(raw)));
        return result;
    }
}
