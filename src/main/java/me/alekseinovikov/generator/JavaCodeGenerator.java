package me.alekseinovikov.generator;

import me.alekseinovikov.parser.ProtoParser;

import java.util.Collection;

public interface JavaCodeGenerator {
    Collection<String> generate(final Collection<ProtoParser.Field.ProtoFieldClass> classes);
}
