package me.alekseinovikov.generator;

import me.alekseinovikov.parser.ProtoParser;

import java.util.Collection;

public interface JavaCodeGenerator {
    Collection<JavaClassCode> generate(final Collection<ProtoParser.Field.ProtoFieldClass> classes);

    public record JavaClassCode(String fullName, String code) {
    }
}
