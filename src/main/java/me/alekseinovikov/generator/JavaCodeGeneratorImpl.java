package me.alekseinovikov.generator;

import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.JavaFile;
import com.palantir.javapoet.MethodSpec;
import com.palantir.javapoet.ParameterSpec;
import com.palantir.javapoet.ParameterizedTypeName;
import com.palantir.javapoet.TypeName;
import com.palantir.javapoet.TypeSpec;
import me.alekseinovikov.parser.ProtoParser;

import javax.lang.model.element.Modifier;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

class JavaCodeGeneratorImpl implements JavaCodeGenerator {

    @Override
    public Collection<JavaClassCode> generate(final Collection<ProtoParser.Field.ProtoFieldClass> classes) {
        final Map<String, JavaClassCode> javaCode = new HashMap<>();
        for (ProtoParser.Field.ProtoFieldClass messageClass : classes) {
            generateMessageClass(messageClass, javaCode);
        }

        return javaCode.values();
    }

    private TypeName generateMessageClass(final ProtoParser.Field.ProtoFieldClass messageClass,
                                          final Map<String, JavaClassCode> javaCode) {
        final var fullName = messageClass.getFullName();
        if (javaCode.containsKey(fullName)) {
            return ClassName.get(messageClass.getPackageName(), messageClass.getName());
        }

        final var name = messageClass.getName();
        final MethodSpec.Builder constructorBuilder = MethodSpec.compactConstructorBuilder();
        messageClass.getFields().forEach(field -> {
            final var typeName = getTypeName(field.type(), javaCode);
            constructorBuilder.addParameter(ParameterSpec.builder(typeName, field.name()).build());
        });

        final TypeSpec newTypeSpec = TypeSpec.recordBuilder(name)
                .addModifiers(Modifier.PUBLIC)
                .recordConstructor(constructorBuilder.build())
                .build();

        final JavaFile javaFile = JavaFile.builder(messageClass.getPackageName(), newTypeSpec)
                .build();
        javaCode.put(fullName, new JavaClassCode(fullName, javaFile.toString()));
        return ClassName.get(messageClass.getPackageName(), name);
    }

    private TypeName getTypeName(final ProtoParser.Field.FieldClass fieldClass,
                                 final Map<String, JavaClassCode> javaCode) {
        return switch (fieldClass) {
            case ProtoParser.Field.JavaFieldClass javaFieldClass -> TypeName.get(javaFieldClass.getJavaClass());
            case ProtoParser.Field.EnumFieldClass enumFieldClass -> buildEnumClass(enumFieldClass, javaCode);
            case ProtoParser.Field.CollectionClass collectionClass -> buildCollectionClass(collectionClass, javaCode);
            case ProtoParser.Field.ProtoFieldClass protoFieldClass -> generateMessageClass(protoFieldClass, javaCode);
            default -> TypeName.get(Object.class);
        };
    }

    private TypeName buildCollectionClass(final ProtoParser.Field.CollectionClass collectionClass,
                                          final Map<String, JavaClassCode> javaCode) {
        final var elementTypeName = getTypeName(collectionClass.getElementClass(), javaCode);
        final var collection = ClassName.get(Collection.class);
        return ParameterizedTypeName.get(collection, elementTypeName);
    }

    private TypeName buildEnumClass(final ProtoParser.Field.EnumFieldClass enumFieldClass,
                                    final Map<String, JavaClassCode> javaCode) {
        final var fullName = enumFieldClass.getFullName();
        if (javaCode.containsKey(fullName)) {
            return ClassName.get(enumFieldClass.getPackageName(), enumFieldClass.getName());
        }

        final var builder = TypeSpec.enumBuilder(ClassName.get(enumFieldClass.getPackageName(), enumFieldClass.getName()))
                .addModifiers(Modifier.PUBLIC);

        enumFieldClass.getOptions()
                .stream()
                .sorted(Comparator.comparing(ProtoParser.Field.EnumFieldClassOption::index))
                .forEach(option -> builder.addEnumConstant(option.name()));

        final var typeSpec = builder.build();
        final JavaFile javaFile = JavaFile.builder(enumFieldClass.getPackageName(), typeSpec).build();

        javaCode.put(fullName, new JavaClassCode(fullName, javaFile.toString()));
        return ClassName.get(enumFieldClass.getPackageName(), enumFieldClass.getName());
    }
}
