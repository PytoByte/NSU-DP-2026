package org.example.app;

import org.example.app.model.Gender;
import org.example.app.model.Person;
import org.example.app.parse.PeopleParser;
import org.example.app.parse.PeopleResolver;
import org.example.app.validate.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PeopleParserTest {
    @TempDir Path temp;
    private PeopleParser parser;
    private PeopleResolver resolver;

    private Map<String, Person> resolve(Path path) throws Exception {
        parser = new PeopleParser(path);
        parser.parse();
        resolver = new PeopleResolver(parser.getPeopleById(), parser.getPending());
        resolver.resolve();
        return resolver.createPeople();
    }

    private Map<String, Person> resolve(String fragments) throws Exception {
        return resolve(Files.writeString(temp.resolve("people.xml"), "<people>" + fragments + "</people>"));
    }

    @Test
    void mergesFragmentsAndResolvesNames() throws Exception {
        var people = resolve(Path.of("src/test/resources/sample.xml"));
        assertEquals(3, people.size());

        Person ann = people.get("P1");
        assertNotNull(ann);
        assertEquals("Ann", ann.firstName());
        assertEquals("Smith", ann.familyName());
        assertEquals(Gender.FEMALE, ann.gender());
        assertEquals(1, ann.childIds().size());
        assertEquals(1, ann.siblingIds().size());
        assertEquals("P3", ann.childIds().iterator().next());

        assertNotNull(people.get("P2").spouseId());
        assertEquals("P1", people.get("P2").spouseId());

        Person cara = people.get("P3");
        assertEquals(Set.of("P1"), cara.parentIds());
        assertTrue(resolver.getMessages().contains("У P3 не найден родственник Unknown Dad"));
    }

    @Test
    void matchesNamesakesByReverseLinksRegardlessOfOrder() throws Exception {
        String first = "<person id='P1' name='Ann Lee'/>";
        String second = "<person id='P2' name='Ann Lee'/>";
        String fragment = "<person name='Ann Lee'><siblings val='P3'/></person>";
        String sibling = "<person id='P3'><siblings val='P2'/></person>";
        for (String xml : new String[]{first + fragment + second + sibling, sibling + second + fragment + first}) {
            var people = resolve(xml);
            assertTrue(resolver.getMessages().isEmpty());
            assertTrue(people.get("P1").siblingIds().isEmpty());
            assertEquals("P3", people.get("P2").siblingIds().iterator().next());
        }
    }

    @Test
    void doesNotGuessWhenNamesakesCannotBeDistinguished() throws Exception {
        var people = resolve("""
                <person id="P1" name="Ann Lee"/>
                <person id="P2" name="Ann Lee"/>
                <person name="Ann Lee"><gender>F</gender></person>
                """);
        assertTrue(people.values().stream().allMatch(p -> p.gender() == null));
        assertEquals("Не удалось сопоставить человека: RawPerson{firstName=Ann, familyName=Lee, gender=FEMALE}", resolver.getMessages().get(0));
    }

    @Test
    void countsSameChildOnceAndReportsIncorrectCounter() throws Exception {
        var people = resolve("""
                <person id="P1">
                  <children><child>Sam Lee</child><son id="P2"/></children>
                  <children-number value="2"/>
                </person>
                <person name="Sam Lee"><id>P2</id></person>
                """);
        assertEquals(1, people.get("P1").childIds().size());
        assertEquals(Gender.MALE, people.get("P2").gender());
        assertEquals(List.of("У P1 число детей по XML - 2, найдено - 1"),
                Validator.validate(parser.getPeopleById().values(), 2));
    }

    @Test
    void reportsConflictingCountsAndKeepsFirstValue() throws Exception {
        resolve("""
                <person id="P1"><children-number value="0"/><children-number value="1"/></person>
                <person id="P1"><siblings-number value="2"/></person>
                <person id="P1"><siblings-number value="3"/><children-number value="0"/></person>
                """);
        var person = parser.getPeopleById().get("P1");
        assertEquals(0, person.getChildrenNumber());
        assertEquals(2, person.getSiblingsNumber());
        assertEquals(List.of("У P1 разные значения children-number: 0 и 1",
                "У P1 разные значения siblings-number: 2 и 3"), parser.getMessages());
    }

    @Test
    void distinguishesUnknownCountFromZero() throws Exception {
        resolve("""
                <person id="P1" name="Ann Lee"/>
                <person name="Ann Lee"><siblings-number value="0"/></person>
                <person id="P2" name="Bob Lee"><siblings-number value="0"/></person>
                <person name="Bob Lee"><siblings-number value="1"/></person>
                """);
        var ann = parser.getPeopleById().get("P1");
        assertNull(ann.getChildrenNumber());
        assertEquals(0, ann.getSiblingsNumber());
        assertEquals(1, parser.getPending().size());
        assertEquals("Bob", parser.getPending().get(0).getFirstName());
    }

    @Test
    void disambiguatesByDeclaredCounts() throws Exception {
        var people = resolve("""
                <person id="P1" name="Ann Lee"><children-number value="0"/></person>
                <person id="P2" name="Ann Lee"><children-number value="1"/></person>
                <person name="Ann Lee"><children-number value="1"/><children><daughter id="P3"/></children></person>
                <person id="P3"/>
                """);
        assertTrue(people.get("P1").childIds().isEmpty());
        assertEquals(1, people.get("P2").childIds().size());
    }

    @Test
    void keepsExplicitIdsButNeverStoresUnresolvedNames() throws Exception {
        var people = resolve("""
                <person id="P1">
                    <parent value="P99"/>
                    <mother>Missing Parent</mother>
                    <spouse>Missing Spouse</spouse>
                    <children><child>Sam Lee</child></children>
                    <siblings val="P2"/>
                </person>
                <person id="P2" name="Sam Lee"/>
                <person id="P3" name="Sam Lee"/>
                """);
        Person person = people.get("P1");
        assertEquals(Set.of("P99"), person.parentIds());
        assertEquals(Set.of("P2"), person.siblingIds());
        assertTrue(person.childIds().isEmpty());
        assertNull(person.spouseId());
        assertEquals(4, resolver.getMessages().size());
    }

    @Test
    void matchesPendingByParentIdEvenWithoutName() throws Exception {
        var people = resolve("""
                <person id="P1"><children><child id="P2"/></children></person>
                <person id="P2"/>
                <person><parent value="P1"/><gender>F</gender></person>
                """);
        assertEquals(Gender.FEMALE, people.get("P2").gender());
        assertEquals(Set.of("P1"), people.get("P2").parentIds());
        assertTrue(parser.getPending().isEmpty());
    }

    @Test
    void usesNamedSiblingInNextRound() throws Exception {
        var people = resolve("""
                <person id="P1" name="Ann Lee"/>
                <person id="P2" name="Ann Lee"/>
                <person id="P3" name="Sam Lee"><siblings val="P2"/></person>
                <person name="Ann Lee"><siblings><brother>Sam Lee</brother></siblings><gender>F</gender></person>
                """);
        assertEquals(Gender.FEMALE, people.get("P2").gender());
        assertEquals(Gender.MALE, people.get("P3").gender());
        assertNull(people.get("P1").gender());
        assertTrue(parser.getPending().isEmpty());
    }

    @Test
    void keepsMostCompletePendingFragment() throws Exception {
        var people = resolve("""
                <person id="P1" name="Ann Lee"/>
                <person id="P2" name="Ann Lee"/>
                <person name="Ann Lee"/>
                <person name="Ann Lee"/>
                <person name="Ann Lee"><children-number value="0"/></person>
                """);
        assertEquals(2, people.size());
        assertEquals(1, parser.getPending().size());
        assertEquals(1, resolver.getMessages().size());
        assertTrue(resolver.getMessages().get(0).contains("childrenNumber=0"));
    }

    @Test
    void keepsDistinctPendingFactsSeparateInEitherOrder() throws Exception {
        String first = "<person name='Ann Lee'><children-number value='1'/></person>";
        String second = "<person name='Ann Lee'><children-number value='2'/></person>";
        String third = "<person name='Ann Lee'><gender>F</gender></person>";
        String name = "<person name='Ann Lee'/>";
        for (String xml : List.of(first + second + third + first + name, name + first + third + second + first)) {
            assertTrue(resolve(xml).isEmpty());
            assertEquals(3, parser.getPending().size());
            assertEquals(3, resolver.getMessages().size());
        }
    }

    @Test
    void copiesResolvedIdsIntoImmutablePerson() throws Exception {
        var people = resolve("""
                <person id="P1"><father>Dan Lee</father></person>
                <person id="P2" name="Dan Lee"/>
                """);
        assertEquals(Set.of("P1"), people.get("P2").childIds());
        assertEquals(Gender.MALE, people.get("P2").gender());
        parser.getPeopleById().get("P1").getParentsById().clear();
        assertEquals(Set.of("P2"), people.get("P1").parentIds());
        assertThrows(UnsupportedOperationException.class, () -> people.get("P1").parentIds().clear());
    }

    @Test
    void keepsDifferentAndIncompleteNamesSeparate() throws Exception {
        resolve("""
                <person name="Ann Lee"/>
                <person name="Bob Lee"/>
                <person><firstname>Ann</firstname></person>
                <person><firstname>Ann</firstname></person>
                """);
        assertEquals(4, parser.getPending().size());
    }

    @Test
    void keepsConflictingMatchesPendingInEitherOrder() throws Exception {
        String first = "<person name='Ann Lee'><gender>F</gender></person>";
        String second = "<person name='Ann Lee'><gender>M</gender></person>";
        for (String fragments : List.of(first + second, second + first)) {
            var people = resolve("<person id='P1' name='Ann Lee'/>" + fragments);
            assertNull(people.get("P1").gender());
            assertEquals(2, parser.getPending().size());
        }
    }
}
