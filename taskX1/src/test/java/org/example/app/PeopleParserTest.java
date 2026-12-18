package org.example.app;

import org.example.app.model.Person;
import org.example.app.parse.PeopleParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import org.junit.jupiter.api.io.TempDir;
import org.example.app.validate.Validator;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PeopleParserTest {
    @Test
    void mergesFragmentsAndResolvesNames() throws Exception {
        PeopleParser parser = new PeopleParser(Path.of("src/test/resources/sample.xml"));
        parser.parse();

        Map<String, Person> people = parser.getPeopleById();
        assertEquals(3, people.size());

        Person ann = people.get("P1");
        assertNotNull(ann);
        assertEquals("Ann", ann.getFirstName());
        assertEquals("Smith", ann.getFamilyName());
        assertEquals(org.example.app.model.Gender.FEMALE, ann.getGender());
        assertEquals(1, ann.getChildren().size());
        assertEquals(1, ann.getSiblings().size());
        assertEquals("P3", ann.getChildren().iterator().next().id());

        assertNotNull(people.get("P2").getSpouse());
        assertEquals("P1", people.get("P2").getSpouse().id());

        Person cara = people.get("P3");
        assertEquals(2, cara.getParents().size());
        assertTrue(cara.getParents().stream().anyMatch(ref -> "P1".equals(ref.id())));
    }

    @TempDir Path temp;

    private PeopleParser parse(String fragments) throws Exception {
        Path input = Files.writeString(temp.resolve("people.xml"), "<people>" + fragments + "</people>");
        PeopleParser parser = new PeopleParser(input);
        parser.parse();
        return parser;
    }

    @Test
    void matchesNamesakesByReverseLinksRegardlessOfOrder() throws Exception {
        String first = "<person id='P1' name='Ann Lee'/>";
        String second = "<person id='P2' name='Ann Lee'/>";
        String fragment = "<person name='Ann Lee'><siblings val='P3'/></person>";
        String sibling = "<person id='P3'><siblings val='P2'/></person>";
        for (String xml : new String[]{first + fragment + second + sibling, sibling + second + fragment + first}) {
            var parser = parse(xml);
            assertTrue(parser.getWarnings().isEmpty());
            var people = parser.getPeopleById();
            assertTrue(people.get("P1").getSiblings().isEmpty());
            assertEquals("P3", people.get("P2").getSiblings().iterator().next().id());
        }
    }

    @Test
    void doesNotGuessWhenNamesakesCannotBeDistinguished() throws Exception {
        var parser = parse("""
                <person id="P1" name="Ann Lee"/>
                <person id="P2" name="Ann Lee"/>
                <person name="Ann Lee"><gender>F</gender></person>
                """);
        assertTrue(parser.getPeopleById().values().stream().allMatch(p -> p.getGender() == null));
        assertEquals("WARN AMBIGUOUS_FRAGMENT name=ann lee", parser.getWarnings().get(0));
    }

    @Test
    void countsSameChildOnceAndReportsIncorrectCounter() throws Exception {
        var parser = parse("""
                <person id="P1">
                  <children><child>Sam Lee</child><son id="P2"/></children>
                  <children-number value="2"/>
                </person>
                <person name="Sam Lee"><id>P2</id></person>
                """);
        var people = parser.getPeopleById();
        assertEquals(1, people.get("P1").getChildren().size());
        assertEquals(org.example.app.model.Gender.MALE, people.get("P2").getGender());
        var validator = new Validator(people, parser.getWarnings(), 2, parser.getFragmentCount());
        assertEquals(java.util.List.of("WARN CHILDREN_NUMBER id=P1 expected=2 actual=1"), validator.validate());
    }

    @Test
    void disambiguatesByDeclaredCounts() throws Exception {
        var parser = parse("""
                <person id="P1" name="Ann Lee"><children-number value="0"/></person>
                <person id="P2" name="Ann Lee"><children-number value="1"/></person>
                <person name="Ann Lee"><children-number value="1"/><children><daughter id="P3"/></children></person>
                <person id="P3"/>
                """);
        assertTrue(parser.getPeopleById().get("P1").getChildren().isEmpty());
        assertEquals(1, parser.getPeopleById().get("P2").getChildren().size());
    }
}
