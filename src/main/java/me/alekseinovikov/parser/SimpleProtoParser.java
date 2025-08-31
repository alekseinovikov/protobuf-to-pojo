package me.alekseinovikov.parser;

import com.google.inject.Guice;
import io.protostuff.compiler.ParserModule;
import io.protostuff.compiler.model.DynamicMessage;
import io.protostuff.compiler.model.Enum;
import io.protostuff.compiler.model.EnumConstant;
import io.protostuff.compiler.model.FieldModifier;
import io.protostuff.compiler.model.FieldType;
import io.protostuff.compiler.model.Message;
import io.protostuff.compiler.model.Proto;
import io.protostuff.compiler.model.ScalarFieldType;
import io.protostuff.compiler.parser.FileReader;
import io.protostuff.compiler.parser.Importer;
import io.protostuff.compiler.parser.MultiPathFileReader;
import io.protostuff.compiler.parser.ProtoContext;

import java.io.File;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

class SimpleProtoParser implements ProtoParser {

    private final Importer importer;
    private final FileReader fileReader;

    public static final String OPTION_JAVA_PACKAGE = "java_package";

    private static final Field.JavaFieldClass INT = new Field.JavaFieldClass(int.class);
    private static final Field.JavaFieldClass OPTIONAL_INT = new Field.JavaFieldClass(Integer.class);

    private static final Field.JavaFieldClass LONG = new Field.JavaFieldClass(long.class);
    private static final Field.JavaFieldClass OPTIONAL_LONG = new Field.JavaFieldClass(Long.class);

    private static final Field.JavaFieldClass FLOAT = new Field.JavaFieldClass(float.class);
    private static final Field.JavaFieldClass OPTIONAL_FLOAT = new Field.JavaFieldClass(Float.class);

    private static final Field.JavaFieldClass DOUBLE = new Field.JavaFieldClass(double.class);
    private static final Field.JavaFieldClass OPTIONAL_DOUBLE = new Field.JavaFieldClass(Double.class);

    private static final Field.JavaFieldClass BOOL = new Field.JavaFieldClass(boolean.class);
    private static final Field.JavaFieldClass OPTIONAL_BOOL = new Field.JavaFieldClass(Boolean.class);

    private static final Field.JavaFieldClass STRING = new Field.JavaFieldClass(String.class);
    private static final Field.JavaFieldClass BYTES = new Field.JavaFieldClass(byte[].class);

    private final Map<String, Field.FieldClass> PROTO_CLASSES_CACHE = new ConcurrentHashMap<>();

    public SimpleProtoParser() {
        final var injector = Guice.createInjector(new ParserModule());
        this.importer = injector.getInstance(Importer.class);
        this.fileReader = new MultiPathFileReader(List.of(Path.of(".")));
    }

    @Override
    public Collection<Field.ProtoFieldClass> parse(final Collection<File> protoFiles) {
        return protoFiles.stream()
                .map(file -> this.importer.importFile(this.fileReader, file.getPath()))
                .map(this::buildClasses)
                .flatMap(Collection::stream)
                .toList();
    }

    private List<Field.ProtoFieldClass> buildClasses(final ProtoContext context) {
        final Proto proto = context.getProto();
        final String packageName = proto.getPackage().getValue();

        return proto.getMessages().stream()
                .map(message -> buildProtoClass(message, packageName))
                .toList();
    }

    private Field.ProtoFieldClass buildProtoClass(final Message message, final String packageName) {
        final var cachedValue = PROTO_CLASSES_CACHE.get(message.getFullyQualifiedName());
        if (cachedValue != null) {
            return cachedValue instanceof Field.ProtoFieldClass protoFieldClass ? protoFieldClass : null;
        }

        final String name = message.getName();
        final List<Field> fields = message.getFields().stream()
                .map(this::buildProtoField)
                .toList();

        final var newClass = new Field.ProtoFieldClass(
                packageName,
                name,
                fields
        );

        PROTO_CLASSES_CACHE.put(message.getFullyQualifiedName(), newClass);
        return newClass;
    }

    private Field buildProtoField(final io.protostuff.compiler.model.Field field) {
        final boolean isOptional = field.hasModifier() && field.getModifier() == FieldModifier.OPTIONAL;
        final boolean isCollection = field.isRepeated();

        final Field.FieldClass fieldClass = getFieldClass(field.getType(), isOptional, isCollection);
        return new Field(field.getName(), fieldClass);
    }

    private Field.FieldClass getFieldClass(final FieldType fieldType, final boolean isOptional, final boolean isCollection) {
        final var fieldClass = switch (fieldType) {
            case ScalarFieldType scalar -> buildScalarField(scalar, isOptional);
            case Enum en -> buildEnumField(en);
            case Message msg -> buildProtoClass(msg, getPackage(msg.getProto()));
            default -> null;
        };

        if (isCollection) {
            return new Field.CollectionClass(fieldClass);
        }

        return fieldClass;
    }

    private Field.JavaFieldClass buildScalarField(final ScalarFieldType scalar, final boolean isOptional) {
        return switch (scalar) {
            case INT32, UINT32, SINT32, FIXED32, SFIXED32 -> isOptional ? OPTIONAL_INT : INT;
            case INT64, UINT64, SINT64, FIXED64, SFIXED64 -> isOptional ? OPTIONAL_LONG : LONG;
            case FLOAT -> isOptional ? OPTIONAL_FLOAT : FLOAT;
            case DOUBLE -> isOptional ? OPTIONAL_DOUBLE : DOUBLE;
            case BOOL -> isOptional ? OPTIONAL_BOOL : BOOL;
            case STRING -> STRING;
            case BYTES -> BYTES;
        };
    }

    private Field.EnumFieldClass buildEnumField(final Enum en) {
        final var cachedValue = PROTO_CLASSES_CACHE.get(en.getFullyQualifiedName());
        if (cachedValue != null) {
            return cachedValue instanceof Field.EnumFieldClass enumFieldClass ? enumFieldClass : null;
        }

        final String packageName = getPackage(en.getProto());
        final var options = en.getConstants().stream()
                .map(this::buildEnumOption)
                .toList();

        final var newClass = new Field.EnumFieldClass(
                packageName,
                en.getName(),
                options
        );
        PROTO_CLASSES_CACHE.put(en.getFullyQualifiedName(), newClass);
        return newClass;
    }

    private Field.EnumFieldClassOption buildEnumOption(final EnumConstant constant) {
        return new Field.EnumFieldClassOption(
                constant.getValue(),
                constant.getName()
        );
    }

    public static String getPackage(Proto proto) {
        DynamicMessage.Value javaPackage = proto.getOptions().get(OPTION_JAVA_PACKAGE);
        if (javaPackage != null) {
            return javaPackage.getString();
        }
        return proto.getPackage().getValue();
    }

}
