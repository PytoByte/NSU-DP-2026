# Task X1

Stream XML with StAX and merge repeated person records by ID. Requires JDK 21 for the Gradle wrapper used here.

## Run

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
./gradlew test
./gradlew run --args="/home/vladimir/Documents/NSU/DP/xml/task_X1/people.xml people_merged.xml"
```

The first argument is the input file. The optional second argument defaults to `people_merged.xml` in the working directory.

## Resolution and validation

- PeopleParser merges fragments by ID into RawPerson objects and keeps records without an ID in pending. Names and IDs use separate maps with gender hints from XML tags.
- PeopleResolver restores reverse links, matches fragments by relative IDs before full names, resolves named relatives and fills missing genders. It repeats these steps until no more changes occur.
- After matching ends, print only the most complete pending fragments for each full name. Keep distinct or conflicting details separate. Unresolved names are reported and omitted from the final XML. Explicit IDs are retained even if the corresponding person is missing.
- Validator checks the root count and declared numbers of children and siblings against resolved IDs. It returns messages without printing them.
- PeopleXmlWriter uses a map of immutable Person records indexed by ID to choose gender-specific relationship tags.
