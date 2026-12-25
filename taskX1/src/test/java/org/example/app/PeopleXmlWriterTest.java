package org.example.app;

import org.example.app.output.PeopleXmlWriter;
import org.example.app.parse.PeopleParser;
import org.example.app.parse.PeopleResolver;
import org.junit.jupiter.api.Test;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PeopleXmlWriterTest {
    @Test
    void writesStructuredXmlWithTypedRelations() throws Exception {
        PeopleParser parser = new PeopleParser(Path.of("src/test/resources/sample.xml"));
        parser.parse();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PeopleResolver resolver = new PeopleResolver(parser.getPeopleById(), parser.getPending());
        resolver.resolve();
        new PeopleXmlWriter(resolver.createPeople()).write(out);

        String xml = out.toString(StandardCharsets.UTF_8);
        assertTrue(xml.contains("\n  <person id=\"P1\">\n    <name>\n      <first>Ann</first>"));
        assertTrue(xml.contains("\n    <children>\n      <son ref=\"P3\"/>\n    </children>"));

        var doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(out.toByteArray()));
        assertEquals("people", doc.getDocumentElement().getTagName());
        assertEquals(3, doc.getElementsByTagName("person").getLength());

        var son = doc.getElementsByTagName("son").item(0);
        assertEquals("P3", son.getAttributes().getNamedItem("ref").getNodeValue());
        var sibling = doc.getElementsByTagName("brother").item(0);
        assertEquals("P2", sibling.getAttributes().getNamedItem("ref").getNodeValue());
        var mother = doc.getElementsByTagName("mother").item(0);
        assertEquals("P1", mother.getAttributes().getNamedItem("ref").getNodeValue());
        assertEquals("female", doc.getElementsByTagName("gender").item(0).getTextContent());
        assertEquals("P2", doc.getElementsByTagName("spouse").item(0)
                .getAttributes().getNamedItem("ref").getNodeValue());
        assertEquals("P1", doc.getElementsByTagName("spouse").item(1)
                .getAttributes().getNamedItem("ref").getNodeValue());
    }
}
