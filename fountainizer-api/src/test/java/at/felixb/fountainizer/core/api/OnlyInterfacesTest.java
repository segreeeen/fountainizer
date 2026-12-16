package at.felixb.fountainizer.core.api;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * The API holds no code: only interfaces with abstract methods, and enums that are only a list of values. Code
 * belongs to the module that owns it, such as the parser, a printer or the editor.
 */
class OnlyInterfacesTest {

    /** What the compiler adds to every enum. */
    private static final Set<String> ENUM_METHODS = Set.of("values", "valueOf", "$values");

    @Test
    void everyTypeIsAnInterfaceWithoutCodeOrAPlainEnum()
            throws IOException, URISyntaxException, ClassNotFoundException {
        List<String> code = new ArrayList<>();
        List<Class<?>> types = types();
        assertFalse(types.isEmpty(), "the classes of the API are found");
        for (Class<?> type : types) {
            if (type.isEnum()) {
                checkEnum(type, code);
            } else if (type.isInterface()) {
                checkInterface(type, code);
            } else {
                code.add(type.getName() + " is a class or record");
            }
        }
        assertEquals(List.of(), code);
    }

    private static void checkInterface(Class<?> type, List<String> code) {
        for (Method method : type.getDeclaredMethods()) {
            if (method.isSynthetic()) {
                continue;
            }
            if (method.isDefault()) {
                code.add(type.getName() + "." + method.getName() + " is a default method");
            } else if (Modifier.isStatic(method.getModifiers())) {
                code.add(type.getName() + "." + method.getName() + " is a static method");
            }
        }
        for (Field field : type.getDeclaredFields()) {
            code.add(type.getName() + "." + field.getName() + " is a constant");
        }
    }

    private static void checkEnum(Class<?> type, List<String> code) {
        for (Method method : type.getDeclaredMethods()) {
            if (!method.isSynthetic() && !ENUM_METHODS.contains(method.getName())) {
                code.add(type.getName() + "." + method.getName() + " is a method of an enum");
            }
        }
        for (Field field : type.getDeclaredFields()) {
            if (!field.isEnumConstant() && !field.isSynthetic()) {
                code.add(type.getName() + "." + field.getName() + " is a field of an enum");
            }
        }
        if (type.getDeclaredConstructors().length > 1
                || type.getDeclaredConstructors()[0].getParameterCount() > 2) {
            code.add(type.getName() + " has a constructor with values");
        }
    }

    /** Every type in the compiled classes of the API, nested ones included. */
    private static List<Class<?>> types() throws IOException, URISyntaxException, ClassNotFoundException {
        Path root = Path.of(Options.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        List<Class<?>> types = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
                String name = root.relativize(file).toString().replace(file.getFileSystem().getSeparator(), ".");
                name = name.substring(0, name.length() - ".class".length());
                if (name.endsWith("module-info") || name.endsWith("package-info")) {
                    continue;
                }
                types.add(Class.forName(name, false, OnlyInterfacesTest.class.getClassLoader()));
            }
        }
        return types;
    }
}
