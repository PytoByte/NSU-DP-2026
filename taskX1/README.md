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

- Collect ID records before resolving fragments with only a full name. For namesakes, compare gender, declared counts, family links and shared children.
- Report unresolved fragments instead of assigning them arbitrarily. Ignore name-only duplicates with no new facts. Check ambiguous counters against all matching people.
- Resolve relative names to IDs and deduplicate links before validating root, children and sibling counts. Warnings appear on stdout.
- Write one person per ID. Use gender-specific relationship tags when possible. Keep unresolved names as text and unknown-gender relationships as parent, child or sibling.
