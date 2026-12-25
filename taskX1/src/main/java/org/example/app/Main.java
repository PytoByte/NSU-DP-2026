package org.example.app;

import org.example.app.output.PeopleXmlWriter;
import org.example.app.parse.PeopleParser;
import org.example.app.parse.PeopleResolver;
import org.example.app.validate.Validator;

import java.io.BufferedOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public final class Main {
    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: Main input.xml [output.xml]");
            return;
        }

        Path input = Path.of(args[0]);
        Path output = args.length > 1 ? Path.of(args[1]) : Path.of("people_merged.xml");

        PeopleParser parser = new PeopleParser(input);
        parser.parse();

        PeopleResolver resolver = new PeopleResolver(parser.getPeopleById(), parser.getPending());
        resolver.resolve();
        parser.getMessages().forEach(System.out::println);
        resolver.getMessages().forEach(System.out::println);
        Validator.validate(parser.getPeopleById().values(), parser.getDeclaredCount()).forEach(System.out::println);
        System.out.printf("Фрагментов %d, людей %d, без ID осталось %d%n",
                parser.getFragmentCount(), parser.getPeopleById().size(), parser.getPending().size());

        try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(output))) {
            new PeopleXmlWriter(resolver.createPeople()).write(out);
        }
        System.out.println("Saved at " + output.toAbsolutePath());
    }
}
