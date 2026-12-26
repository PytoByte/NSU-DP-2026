package org.example.app.output;

import org.example.app.model.Gender;
import org.example.app.model.Person;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import java.io.OutputStream;
import java.util.Map;

public final class PeopleXmlWriter {
    private final Map<String, Person> people;

    public PeopleXmlWriter(Map<String, Person> people) {
        this.people = people;
    }

    public void write(OutputStream out) throws XMLStreamException {
        XMLStreamWriter w = XMLOutputFactory.newFactory().createXMLStreamWriter(out, "UTF-8");
        try {
            w.writeStartDocument("UTF-8", "1.0");
            indent(w, 0);
            w.writeStartElement("people");
            w.writeAttribute("count", Integer.toString(people.size()));

            for (Person person : people.values()) {
                writePerson(w, person);
            }

            indent(w, 0);
            w.writeEndElement();
            w.writeCharacters("\n");
            w.writeEndDocument();
            w.flush();
        } finally {
            w.close();
        }
    }

    private void writePerson(XMLStreamWriter w, Person person) throws XMLStreamException {
        indent(w, 1);
        w.writeStartElement("person");
        w.writeAttribute("id", person.id());

        if (person.firstName() != null || person.familyName() != null) {
            indent(w, 2);
            w.writeStartElement("name");
            writeText(w, 3, "first", person.firstName());
            writeText(w, 3, "family", person.familyName());
            indent(w, 2);
            w.writeEndElement();
        }
        if (person.gender() != null) {
            writeText(w, 2, "gender", person.gender().xmlValue());
        }
        writeRef(w, 2, "spouse", person.spouseId());

        writeGroup(w, "parents", person.parentIds(), "parent", "father", "mother");
        writeGroup(w, "children", person.childIds(), "child", "son", "daughter");
        writeGroup(w, "siblings", person.siblingIds(), "sibling", "brother", "sister");
        indent(w, 1);
        w.writeEndElement();
    }

    private void writeRef(XMLStreamWriter w, int depth, String tag, String id) throws XMLStreamException {
        if (id == null) {
            return;
        }
        indent(w, depth);
        w.writeEmptyElement(tag);
        w.writeAttribute("ref", id);
    }

    private void writeGroup(XMLStreamWriter w, String group, java.util.Set<String> ids,
                            String generic, String male, String female) throws XMLStreamException {
        if (ids.isEmpty()) {
            return;
        }
        indent(w, 2);
        w.writeStartElement(group);
        for (String id : ids) {
            Person relative = people.get(id);
            Gender gender = relative == null ? null : relative.gender();
            writeRef(w, 3, gender == null ? generic : gender == Gender.MALE ? male : female, id);
        }
        indent(w, 2);
        w.writeEndElement();
    }

    private static void indent(XMLStreamWriter w, int depth) throws XMLStreamException {
        w.writeCharacters("\n" + "  ".repeat(depth));
    }

    private void writeText(XMLStreamWriter w, int depth, String tag, String value) throws XMLStreamException {
        if (value != null) {
            indent(w, depth);
            w.writeStartElement(tag);
            w.writeCharacters(value);
            w.writeEndElement();
        }
    }

}
