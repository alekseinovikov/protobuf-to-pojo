package me.alekseinovikov.parser;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.io.File;
import java.util.Collection;

public interface ProtoParser {

    Collection<Field.ProtoFieldClass> parse(final Collection<File> protoFiles);


    record Field(
            String name,
            FieldClass type
    ) {

        public sealed static class FieldClass permits JavaFieldClass, EnumFieldClass, ProtoFieldClass, CollectionClass {
        }

        @Getter
        @RequiredArgsConstructor
        public static final class CollectionClass extends FieldClass {
            private final FieldClass elementClass;
        }

        @Getter
        @RequiredArgsConstructor
        public static final class JavaFieldClass extends FieldClass {
            private final Class<?> javaClass;
        }

        @Getter
        @RequiredArgsConstructor
        public static final class EnumFieldClass extends FieldClass {
            private final String packageName;
            private final String name;
            private final Collection<EnumFieldClassOption> options;

            public String getFullName() {
                return packageName + "." + name;
            }
        }

        public record EnumFieldClassOption(int index, String name) {
        }

        @Getter
        @RequiredArgsConstructor
        public static final class ProtoFieldClass extends FieldClass {
            private final String packageName;
            private final String name;
            private final Collection<Field> fields;

            public String getFullName() {
                return packageName + "." + name;
            }
        }

    }

}
