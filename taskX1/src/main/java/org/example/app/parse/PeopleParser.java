package org.example.app.parse;

import org.example.app.model.Gender;
import org.example.app.model.RawPerson;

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
    private final Map<String, RawPerson> peopleById = new LinkedHashMap<>();
    private final List<RawPerson> pending = new ArrayList<>();
    private final List<String> messages = new ArrayList<>();
    private int declaredCount = -1;
    private int fragmentCount = 0;

    public PeopleParser(Path input) {
        this.input = input;
    }

    public void parse() throws IOException, XMLStreamException {
        XMLInputFactory factory = XMLInputFactory.newFactory();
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
                        RawPerson fragment = readPerson(r);
                        String id = fragment.getId();
                        if (id == null) {
                            pending.add(fragment);
                        } else {
                            RawPerson existing = peopleById.putIfAbsent(id, fragment);
                            if (existing != null) {
                                checkCount(existing, "children-number", existing.getChildrenNumber(), fragment.getChildrenNumber());
                                checkCount(existing, "siblings-number", existing.getSiblingsNumber(), fragment.getSiblingsNumber());
                                existing.merge(fragment);
                            }
                        }
                    }
                }
            } finally {
                r.close();
            }
        }
    }

    private RawPerson readPerson(XMLStreamReader r) throws XMLStreamException {
        RawPerson p = new RawPerson();
        p.setId(attr(r, "id"));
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
                            p.addSiblingId(normalize(id), null);
                        }
                    }
                }
                case "id" -> p.setId(value(r));
                case "first", "firstname" -> p.setFirstName(value(r));
                case "surname", "family", "family-name" -> p.setFamilyName(value(r));
                case "gender" -> p.setGender(Gender.parse(value(r)));
                case "spouce", "spouse", "wife", "husband", "father", "mother", "parent",
                     "son", "daughter", "child", "brother", "sister", "sibling" ->
                        readRelative(p, tag, value(r));
                case "children-number", "siblings-number" -> readCount(r, p, tag);
                default -> skip(r);
            }
        }
        if (name != null) {
            int split = name.lastIndexOf(' ');
            if (p.getFirstName() == null) {
                p.setFirstName(split < 0 ? name : name.substring(0, split));
            }
            if (p.getFamilyName() == null && split >= 0) {
                p.setFamilyName(name.substring(split + 1));
            }
        }
        return p;
    }

    private static void readRelative(RawPerson person, String tag, String text) {
        if (text == null) {
            return;
        }
        Gender gender = switch (tag) {
            case "father", "son", "brother", "husband" -> Gender.MALE;
            case "mother", "daughter", "sister", "wife" -> Gender.FEMALE;
            default -> null;
        };
        boolean isId = text.matches("P[0-9]+");
        switch (tag) {
            case "father", "mother", "parent" -> {
                if (isId) {
                    person.addParentId(text, gender);
                } else {
                    person.addParentName(text, gender);
                }
            }
            case "son", "daughter", "child" -> {
                if (isId) {
                    person.addChildId(text, gender);
                } else {
                    person.addChildName(text, gender);
                }
            }
            case "brother", "sister", "sibling" -> {
                if (isId) {
                    person.addSiblingId(text, gender);
                } else {
                    person.addSiblingName(text, gender);
                }
            }
            default -> {
                if (isId) {
                    person.setSpouseId(text);
                } else {
                    person.setSpouseName(text);
                }
                person.setSpouseGender(gender);
            }
        }
    }

    // При противоречии сохраняем первое указанное значение.
    private void checkCount(RawPerson person, String tag, Integer known, Integer incoming) {
        if (known != null && incoming != null && !known.equals(incoming)) {
            String owner = person.getId() == null ? "фрагмента " + fragmentCount : person.getId();
            messages.add("У " + owner + " разные значения " + tag + ": " + known + " и " + incoming);
        }
    }

    private void readCount(XMLStreamReader r, RawPerson person, String tag) throws XMLStreamException {
        String text = value(r);
        try {
            int number = Integer.parseInt(text);
            boolean children = "children-number".equals(tag);
            Integer known = children ? person.getChildrenNumber() : person.getSiblingsNumber();
            if (known != null) {
                checkCount(person, tag, known, number);
            } else if (children) {
                person.setChildrenNumber(number);
            } else {
                person.setSiblingsNumber(number);
            }
        } catch (NumberFormatException e) {
            messages.add("Некорректный счётчик " + tag + " во фрагменте " + fragmentCount);
        }
    }

    private static String normalize(String text) {
        if (text == null) {
            return null;
        }
        String result = text.trim().replaceAll("\\s+", " ");
        if (result.isEmpty() || result.equalsIgnoreCase("NONE") || result.equalsIgnoreCase("UNKNOWN")) {
            return null;
        }
        return result;
    }

    private static String value(XMLStreamReader r) throws XMLStreamException {
        for (String attribute : List.of("id", "value", "name")) {
            String value = attr(r, attribute);
            if (value != null) {
                return value;
            }
        }
        return normalize(r.getElementText());
    }

    private static String attr(XMLStreamReader r, String name) {
        return normalize(r.getAttributeValue(null, name));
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

    public Map<String, RawPerson> getPeopleById() {
        return peopleById;
    }

    public List<RawPerson> getPending() {
        return pending;
    }

    public List<String> getMessages() {
        return messages;
    }

    public int getDeclaredCount() {
        return declaredCount;
    }

    public int getFragmentCount() {
        return fragmentCount;
    }
}
