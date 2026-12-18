package org.example.app.parse;

import org.example.app.model.Gender;
import org.example.app.model.Person;
import org.example.app.model.PersonRef;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static javax.xml.stream.XMLStreamConstants.*;

public final class PeopleParser {
    private final Path input;
    private final Map<String, Person> people = new LinkedHashMap<>();
    private final List<String> warnings = new ArrayList<>();
    private int declaredCount = -1;
    private int fragmentCount;

    public PeopleParser(Path input) {
        this.input = input;
    }

    public void parse() throws IOException, XMLStreamException {
        people.clear();
        warnings.clear();
        fragmentCount = 0;
        declaredCount = -1;
        List<Person> pending = new ArrayList<>();
        XMLInputFactory factory = XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        try (var in = Files.newInputStream(input)) {
            var r = factory.createXMLStreamReader(in);
            try {
                while (r.hasNext()) {
                    if (r.next() != START_ELEMENT) {
                        continue;
                    }
                    if ("people".equals(r.getLocalName())) {
                        String count = attr(r, "count");
                        if (count != null) {
                            declaredCount = Integer.parseInt(count);
                        }
                    } else if ("person".equals(r.getLocalName())) {
                        fragmentCount++;
                        Person p = readPerson(r);
                        if (p.getId() == null) {
                            pending.add(p);
                        } else {
                            people.computeIfAbsent(p.getId(), Person::new).merge(p);
                        }
                    }
                }
            } finally {
                r.close();
            }
        }
        new PeopleResolver(people, warnings).resolve(pending);
    }

    private Person readPerson(XMLStreamReader r) throws XMLStreamException {
        Person p = new Person(attr(r, "id"));
        String name = attr(r, "name");
        while (r.hasNext()) {
            int event = r.next();
            if (event == END_ELEMENT && "person".equals(r.getLocalName())) {
                break;
            }
            if (event != START_ELEMENT) {
                continue;
            }
            String tag = r.getLocalName();
            switch (tag) {
                case "fullname", "children" -> { }
                case "siblings" -> {
                    String ids = attr(r, "val");
                    if (ids != null) {
                        for (String id : ids.split(" ")) {
                            add(p.getSiblings(), PersonRef.of(Person.normalize(id), null));
                        }
                    }
                }
                case "id" -> p.mergeId(value(r));
                case "first", "firstname" -> p.mergeFirstName(value(r));
                case "surname", "family", "family-name" -> p.mergeFamilyName(value(r));
                case "gender" -> p.mergeGender(Gender.parse(value(r)));
                case "spouce", "spouse", "wife", "husband" -> p.mergeSpouse(reference(r, tag));
                case "father", "mother", "parent" -> add(p.getParents(), reference(r, tag));
                case "son", "daughter", "child" -> add(p.getChildren(), reference(r, tag));
                case "brother", "sister", "sibling" -> add(p.getSiblings(), reference(r, tag));
                case "children-number" -> readCount(r, p.getChildrenNumbers());
                case "siblings-number" -> readCount(r, p.getSiblingsNumbers());
                default -> skip(r);
            }
        }
        if (name != null) {
            int split = name.lastIndexOf(' ');
            if (p.getFirstName() == null) {
                p.mergeFirstName(split < 0 ? name : name.substring(0, split));
            }
            if (p.getFamilyName() == null && split >= 0) {
                p.mergeFamilyName(name.substring(split + 1));
            }
        }
        return p;
    }

    private static void add(Set<PersonRef> refs, PersonRef ref) {
        if (ref != null) {
            refs.add(ref);
        }
    }

    private static PersonRef reference(XMLStreamReader r, String tag) throws XMLStreamException {
        Gender gender = switch (tag) {
            case "father", "son", "brother", "husband" -> Gender.MALE;
            case "mother", "daughter", "sister", "wife" -> Gender.FEMALE;
            default -> null;
        };
        return PersonRef.of(value(r), gender);
    }

    private void readCount(XMLStreamReader r, Set<Integer> counts) throws XMLStreamException {
        String tag = r.getLocalName();
        String text = value(r);
        try {
            counts.add(Integer.parseInt(text));
        } catch (NumberFormatException e) {
            warnings.add("WARN INVALID_COUNT tag=" + tag + " fragment=" + fragmentCount);
        }
    }

    private static String value(XMLStreamReader r) throws XMLStreamException {
        String v = attr(r, "id");
        if (v == null) {
            v = attr(r, "value");
        }
        if (v == null) {
            v = attr(r, "name");
        }
        String text = r.getElementText();
        return v == null ? Person.normalize(text) : v;
    }

    private static String attr(XMLStreamReader r, String name) {
        return Person.normalize(r.getAttributeValue(null, name));
    }

    private static void skip(XMLStreamReader r) throws XMLStreamException {
        int depth = 1;
        while (depth > 0) {
            int event = r.next();
            if (event == START_ELEMENT) {
                depth++;
            }
            if (event == END_ELEMENT) {
                depth--;
            }
        }
    }

    public Map<String, Person> getPeopleById() {
        return people;
    }
    public List<String> getWarnings() {
        return warnings;
    }
    public int getDeclaredCount() {
        return declaredCount;
    }
    public int getFragmentCount() {
        return fragmentCount;
    }
}
