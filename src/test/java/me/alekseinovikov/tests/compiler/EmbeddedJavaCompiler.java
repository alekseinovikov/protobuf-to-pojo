package me.alekseinovikov.tests.compiler;

import me.alekseinovikov.generator.JavaCodeGenerator;

import javax.tools.DiagnosticCollector;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class EmbeddedJavaCompiler {

    private final JavaCompiler compiler;

    public EmbeddedJavaCompiler() {
        this.compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new IllegalStateException("Java compiler not found. Make sure you are running with a JDK, not just a JRE.");
        }
    }

    public Collection<CompiledClass> compile(final Collection<JavaCodeGenerator.JavaClassCode> codes) throws EmbeddedCompilationException {
        final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        final InMemoryJavaFileManager fileManager = new InMemoryJavaFileManager(compiler.getStandardFileManager(diagnostics, null, null));

        final List<StringJavaFileObject> javaFiles = codes.stream()
                .map(code -> new StringJavaFileObject(code.fullName(), code.code()))
                .toList();
        final JavaCompiler.CompilationTask task = compiler.getTask(
                null, // Writer for compilation output
                fileManager,
                diagnostics,
                null, // Options
                null, // Classes for annotation processing
                javaFiles); // Compilation units

        boolean success = task.call();
        if (!success) {
            final String diagnostocsMessage = diagnostics.getDiagnostics().stream()
                    .map(d -> d.getMessage(null))
                    .collect(Collectors.joining("\n"));
            throw new EmbeddedCompilationException("Failed to compile code: " + diagnostocsMessage);
        }

        try {
            return codes.stream()
                    .map(code -> {
                        final var bytes = fileManager.getByteCode().get(code.fullName());
                        final var classLoader = new DynamicClassLoader(bytes);
                        try {
                            final var clazz = classLoader.findClass(code.fullName());
                            return new CompiledClass(code.fullName(), clazz);
                        } catch (ClassNotFoundException e) {
                            throw new RuntimeException(e);
                        }
                    }).toList();
        } catch (Exception e) {
            throw new EmbeddedCompilationException(e.getMessage());
        }
    }

    public record CompiledClass(String fullName, Class<?> clazz) {
    }

    public static class EmbeddedCompilationException extends Exception {
        public EmbeddedCompilationException(String message) {
            super(message);
        }
    }

    static class ByteArrayJavaFileObject extends SimpleJavaFileObject {
        private final ByteArrayOutputStream bos = new ByteArrayOutputStream();

        ByteArrayJavaFileObject(String name, Kind kind) {
            super(URI.create("string:///" + name.replace('.', '/') + kind.extension), kind);
        }

        public byte[] getBytes() {
            return bos.toByteArray();
        }

        @Override
        public OutputStream openOutputStream() throws IOException {
            return bos;
        }
    }

    static class DynamicClassLoader extends ClassLoader {
        private final byte[] classBytes;

        public DynamicClassLoader(final byte[] classBytes) {
            super(ClassLoader.getSystemClassLoader());
            this.classBytes = classBytes;
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            if (classBytes == null) {
                return super.findClass(name);
            }

            return defineClass(name, classBytes, 0, classBytes.length);
        }
    }

    static class InMemoryJavaFileManager extends ForwardingJavaFileManager<JavaFileManager> {
        private final Map<String, ByteArrayJavaFileObject> compiledClasses = new HashMap<>();

        InMemoryJavaFileManager(JavaFileManager fileManager) {
            super(fileManager);
        }

        @Override
        public JavaFileObject getJavaFileForOutput(Location location, String className, JavaFileObject.Kind kind, FileObject sibling) {
            final ByteArrayJavaFileObject output = new ByteArrayJavaFileObject(className, kind);
            compiledClasses.put(className, output);
            return output;
        }

        public Map<String, byte[]> getByteCode() {
            Map<String, byte[]> byteCodeMap = new HashMap<>();
            for (Map.Entry<String, ByteArrayJavaFileObject> entry : compiledClasses.entrySet()) {
                byteCodeMap.put(entry.getKey(), entry.getValue().getBytes());
            }
            return byteCodeMap;
        }
    }

    static class StringJavaFileObject extends SimpleJavaFileObject {
        final String code;

        StringJavaFileObject(String className, String code) {
            super(URI.create("string:///" + className.replace('.', '/') + Kind.SOURCE.extension), Kind.SOURCE);
            this.code = code;
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return code;
        }
    }


}