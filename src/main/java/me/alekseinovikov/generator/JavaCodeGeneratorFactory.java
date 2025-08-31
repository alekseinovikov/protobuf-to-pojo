package me.alekseinovikov.generator;

public class JavaCodeGeneratorFactory {
    private JavaCodeGeneratorFactory() {
    }

    public static JavaCodeGenerator simple() {
        return new JavaCodeGeneratorImpl();
    }
}
