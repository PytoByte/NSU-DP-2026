package org.example.app.output;

import org.example.app.model.Gender;
import org.example.app.model.Person;
import org.example.app.model.PersonRef;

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
        w.writeStartDocument("UTF-8", "1.0");
        w.writeStartElement("people");
        w.writeAttribute("count", Integer.toString(people.size()));

        for (Person person : people.values()) {
            w.writeStartElement("person");
            w.writeAttribute("id", person.getId());

            if (person.getFirstName() != null || person.getFamilyName() != null) {
                w.writeStartElement("name");
                writeText(w, "first", person.getFirstName());
                writeText(w, "family", person.getFamilyName());
                w.writeEndElement();
            }
            if (person.getGender() != null) {
                writeText(w, "gender", person.getGender().xmlValue());
            }
            writeRef(w, "spouse", person.getSpouse());

            writeGroup(w, "parents", person.getParents(), "parent", "father", "mother");
            writeGroup(w, "children", person.getChildren(), "child", "son", "daughter");
            writeGroup(w, "siblings", person.getSiblings(), "sibling", "brother", "sister");
            w.writeEndElement();
        }

        w.writeEndElement();
        w.writeEndDocument();
        w.flush();
        w.close();
    }

    private void writeRef(XMLStreamWriter w, String tag, PersonRef ref) throws XMLStreamException {
        if (ref == null) {
            return;
        }
        String id = ref.id();
        w.writeStartElement(tag);
        if (id != null) {
            w.writeAttribute("ref", id);
        } else {
            w.writeCharacters(ref.name());
        }
        w.writeEndElement();
    }

    private void writeGroup(XMLStreamWriter w, String group, java.util.Set<PersonRef> refs,
                            String generic, String male, String female) throws XMLStreamException {
        if (refs.isEmpty()) {
            return;
        }
        w.writeStartElement(group);
        for (PersonRef ref : refs) {
            Person relative = ref.id() == null ? null : people.get(ref.id());
            Gender gender = relative == null ? ref.gender() : relative.getGender();
            writeRef(w, gender == null ? generic : gender == Gender.MALE ? male : female, ref);
        }
        w.writeEndElement();
    }

    private void writeText(XMLStreamWriter w, String tag, String value) throws XMLStreamException {
        if (value != null) {
            w.writeStartElement(tag);
            w.writeCharacters(value);
            w.writeEndElement();
        }
    }

}
