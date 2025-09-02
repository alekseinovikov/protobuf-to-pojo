package me.alekseinovikov.tests;

import me.alekseinovikov.generator.JavaCodeGenerator;
import me.alekseinovikov.generator.JavaCodeGeneratorFactory;
import me.alekseinovikov.parser.ProtoParser;
import me.alekseinovikov.parser.ProtoParserFactory;
import me.alekseinovikov.tests.compiler.EmbeddedJavaCompiler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

class ProtoParserTest {

    private final ProtoParser parser = ProtoParserFactory.simple();
    private final JavaCodeGenerator codeGenerator = JavaCodeGeneratorFactory.simple();
    private final EmbeddedJavaCompiler compiler = new EmbeddedJavaCompiler();

    @Test
    @DisplayName("Simple proto test")
    void parse() {
        final Collection<ProtoParser.Field.ProtoFieldClass> classes = parser.parse(loadProtoFiles());

        // Top-level: messages should be parsed as classes: Order and OrderItem
        assertThat(classes).as("Parsed classes collection must not be null").isNotNull();
        assertThat(classes).as("There must be exactly 2 message classes parsed").hasSize(2);

        final var orderClass = findClassByName(classes, "Order");
        final var orderItemClass = findClassByName(classes, "OrderItem");
        assertThat(orderClass).isNotNull();
        assertThat(orderItemClass).isNotNull();

        // Package and full name checks
        assertThat(orderClass.getPackageName()).isEqualTo("me.alekseinovikov.proto");
        assertThat(orderClass.getName()).isEqualTo("Order");
        assertThat(orderClass.getFullName()).isEqualTo("me.alekseinovikov.proto.Order");

        assertThat(orderItemClass.getPackageName()).isEqualTo("me.alekseinovikov.proto");
        assertThat(orderItemClass.getName()).isEqualTo("OrderItem");
        assertThat(orderItemClass.getFullName()).isEqualTo("me.alekseinovikov.proto.OrderItem");

        // Fields for Order
        assertThat(orderClass.getFields()).as("Order must have 3 fields").hasSize(3);
        final var orderId = findFieldByName(orderClass.getFields(), "id");
        final var orderName = findFieldByName(orderClass.getFields(), "name");
        final var orderItems = findFieldByName(orderClass.getFields(), "items");

        assertThat(orderId.type()).as("id should be a Java scalar type").isInstanceOf(ProtoParser.Field.JavaFieldClass.class);
        final var idType = (ProtoParser.Field.JavaFieldClass) orderId.type();
        assertThat(idType.getJavaClass()).as("int32 should map to Integer").isEqualTo(int.class);

        assertThat(orderName.type()).as("name should be a Java scalar type").isInstanceOf(ProtoParser.Field.JavaFieldClass.class);
        final var nameType = (ProtoParser.Field.JavaFieldClass) orderName.type();
        assertThat(nameType.getJavaClass()).as("string should map to String").isEqualTo(String.class);

        assertThat(orderItems.type()).as("items should be a collection (repeated)").isInstanceOf(ProtoParser.Field.CollectionClass.class);
        final var itemsCollection = (ProtoParser.Field.CollectionClass) orderItems.type();
        assertThat(itemsCollection.getElementClass()).as("items element should be a message type").isInstanceOf(ProtoParser.Field.ProtoFieldClass.class);
        final var itemsElementType = (ProtoParser.Field.ProtoFieldClass) itemsCollection.getElementClass();
        assertThat(itemsElementType.getFullName()).isEqualTo("me.alekseinovikov.proto.OrderItem");

        // Fields for OrderItem
        assertThat(orderItemClass.getFields()).as("OrderItem must have 3 fields").hasSize(3);
        final var itemName = findFieldByName(orderItemClass.getFields(), "name");
        final var itemCount = findFieldByName(orderItemClass.getFields(), "count");
        final var itemType = findFieldByName(orderItemClass.getFields(), "type");

        assertThat(itemName.type()).isInstanceOf(ProtoParser.Field.JavaFieldClass.class);
        final var itemNameType = (ProtoParser.Field.JavaFieldClass) itemName.type();
        assertThat(itemNameType.getJavaClass()).as("string should map to String").isEqualTo(String.class);

        assertThat(itemCount.type()).isInstanceOf(ProtoParser.Field.JavaFieldClass.class);
        final var itemCountType = (ProtoParser.Field.JavaFieldClass) itemCount.type();
        assertThat(itemCountType.getJavaClass()).as("int64 should map to Long").isEqualTo(Long.class);

        assertThat(itemType.type()).as("type should be an enum").isInstanceOf(ProtoParser.Field.EnumFieldClass.class);
        final var enumType = (ProtoParser.Field.EnumFieldClass) itemType.type();
        assertThat(enumType.getPackageName()).isEqualTo("me.alekseinovikov.proto");
        assertThat(enumType.getName()).isEqualTo("OrderItemType");
        assertThat(enumType.getFullName()).isEqualTo("me.alekseinovikov.proto.OrderItemType");

        // Enum options check (REGULAR=0, DISCOUNT=1)
        final Map<String, Integer> optionsMap = enumType.getOptions().stream()
                .collect(Collectors.toMap(ProtoParser.Field.EnumFieldClassOption::name, ProtoParser.Field.EnumFieldClassOption::index));
        assertThat(optionsMap).hasSize(2)
                .containsEntry("REGULAR", 0)
                .containsEntry("DISCOUNT", 1);
    }

    @Test
    @DisplayName("Simple proto test with code generation and checking using Java Compiler")
    void testWithCodeGeneration() {
        final Collection<ProtoParser.Field.ProtoFieldClass> classes = parser.parse(loadProtoFiles());
        final Collection<JavaCodeGenerator.JavaClassCode> generatedCode = codeGenerator.generate(classes);

        try {
            final var loadedClasses = compiler.compile(generatedCode);
            assertThat(loadedClasses).isNotNull();
            assertThat(loadedClasses).hasSize(generatedCode.size());
        } catch (EmbeddedJavaCompiler.EmbeddedCompilationException e) {
            fail("Failed to compile generated code: " + e.getMessage());
        }
    }

    private ProtoParser.Field.ProtoFieldClass findClassByName(Collection<ProtoParser.Field.ProtoFieldClass> classes, String name) {
        return classes.stream().filter(c -> Objects.equals(c.getName(), name)).findFirst().orElse(null);
    }

    private ProtoParser.Field findFieldByName(Collection<ProtoParser.Field> fields, String name) {
        return fields.stream().filter(f -> Objects.equals(f.name(), name)).findFirst().orElseThrow();
    }

    private List<File> loadProtoFiles() {
        final var file = new File("simple.proto");
        return List.of(file);
    }
}