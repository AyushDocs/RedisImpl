package requests;

import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public final class CommandRegistry {

    private static final String SCAN_PACKAGE = "requests";
    private static final String SCAN_PATH = SCAN_PACKAGE.replace('.', '/');

    private CommandRegistry() {
        // utility class - not instantiable
    }

    private static final class Holder {
        private static final Map<Registration, RequestCreator> CREATORS = discover();
        private static final Map<CommandContext, Map<requests.model.Command, RequestCreator>>
                BY_CONTEXT = groupByContext(CREATORS);
    }

    public static Optional<RequestCreator> find(
            CommandContext context, requests.model.Command command) {
        Map<requests.model.Command, RequestCreator> creators = Holder.BY_CONTEXT.get(context);
        return creators == null ? Optional.empty() : Optional.ofNullable(creators.get(command));
    }

    private static Map<CommandContext, Map<requests.model.Command, RequestCreator>>
            groupByContext(Map<Registration, RequestCreator> creators) {
        Map<CommandContext, Map<requests.model.Command, RequestCreator>> grouped =
                new HashMap<>();
        for (Map.Entry<Registration, RequestCreator> entry : creators.entrySet()) {
            Registration registration = entry.getKey();
            grouped.computeIfAbsent(registration.context(), ignored -> new HashMap<>())
                    .put(requests.model.Command.of(registration.commandName()), entry.getValue());
        }
        Map<CommandContext, Map<requests.model.Command, RequestCreator>> immutable =
                new HashMap<>();
        grouped.forEach((context, handlers) -> immutable.put(context, Map.copyOf(handlers)));
        return Map.copyOf(immutable);
    }

    private static Map<Registration, RequestCreator> discover() {
        Map<Registration, RequestCreator> creators = new HashMap<>();
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        if (classLoader == null) {
            classLoader = CommandRegistry.class.getClassLoader();
        }

        try {
            for (String className : discoverClassNames(classLoader)) {
                Class<?> type = Class.forName(className, false, classLoader);
                if (isCommandHandler(type)) {
                    registerProvider(creators, type);
                }
            }
        } catch (IOException | URISyntaxException | ReflectiveOperationException e) {
            throw new IllegalStateException(
                    "Could not discover command handlers under " + SCAN_PACKAGE, e);
        }

        if (creators.isEmpty()) {
            throw new IllegalStateException(
                    "No @Command handlers found under " + SCAN_PACKAGE);
        }
        return Map.copyOf(creators);
    }

    private static boolean isCommandHandler(Class<?> type) {
        if (!findAnnotations(type, Command.class).isEmpty()) {
            return true;
        }
        return RequestCreator.class.isAssignableFrom(type)
                && !findAnnotations(type, Component.class).isEmpty();
    }

    private static void registerProvider(
            Map<Registration, RequestCreator> creators,
            Class<?> type) throws ReflectiveOperationException {
        if (!RequestCreator.class.isAssignableFrom(type)) {
            throw new IllegalStateException(
                    "@Command class must implement RequestCreator: " + type.getName());
        }
        if (type.isInterface() || Modifier.isAbstract(type.getModifiers())) {
            throw new IllegalStateException(
                    "@Command class must be concrete: " + type.getName());
        }
        if (type.isMemberClass() && !Modifier.isStatic(type.getModifiers())) {
            throw new IllegalStateException(
                    "@Command member class must be static: " + type.getName());
        }

        ResolvedMetadata metadata = resolveMetadata(type);
        String rawName = metadata.commandName();
        if (rawName == null || rawName.isBlank()) {
            throw new IllegalStateException(
                    "@Command must declare a command name or inherit one from "
                            + "@CommandComponent: " + type.getName());
        }
        requests.model.Command command = requests.model.Command.of(rawName);

        CommandContext[] contexts = metadata.contexts();
        if (contexts.length == 0) {
            throw new IllegalStateException(
                    "@Command must declare contexts or inherit them from "
                            + "@CommandComponent: " + type.getName());
        }

        Constructor<?> constructor = type.getDeclaredConstructor();
        if (!constructor.trySetAccessible()) {
            throw new IllegalStateException(
                    "Command handler constructor is inaccessible: " + type.getName());
        }
        RequestCreator provider = (RequestCreator) constructor.newInstance();

        for (CommandContext context : contexts) {
            if (context == null) {
                throw new IllegalStateException(
                        "Null command context in @Command: " + type.getName());
            }
            Registration key = new Registration(context, command.getName());
            if (creators.putIfAbsent(key, provider) != null) {
                throw new IllegalStateException(
                        "Duplicate @Command for " + context + " " + command
                                + ": " + type.getName());
            }
        }
    }

    private static ResolvedMetadata resolveMetadata(Class<?> type) {
        List<String> commandNames = new ArrayList<>();
        List<CommandContext[]> contexts = new ArrayList<>();

        List<Command> commands = findAnnotations(type, Command.class);
        for (Command command : commands) {
            commandNames.add(command.value());
            contexts.add(command.contexts());
        }

        List<Component> components = new ArrayList<>();
        components.addAll(findAnnotations(type, Component.class));
        for (Class<?> enclosing = type.getEnclosingClass();
                enclosing != null; enclosing = enclosing.getEnclosingClass()) {
            components.addAll(findAnnotations(enclosing, Component.class));
        }
        for (Component component : components) {
            commandNames.add(component.value());
            contexts.add(component.contexts());
        }

        String selectedCommand = "";
        for (String candidate : commandNames) {
            if (candidate != null && !candidate.isBlank()) {
                selectedCommand = candidate;
                break;
            }
        }

        CommandContext[] selectedContexts = new CommandContext[0];
        for (CommandContext[] candidate : contexts) {
            if (candidate != null && candidate.length > 0) {
                selectedContexts = candidate;
                break;
            }
        }

        return new ResolvedMetadata(selectedCommand, selectedContexts);
    }

    private record ResolvedMetadata(String commandName, CommandContext[] contexts) {
    }

    private static <A extends Annotation> List<A> findAnnotations(
            Class<?> type, Class<A> annotationType) {
        List<A> result = new ArrayList<>();
        Set<Class<?>> visited = new HashSet<>();
        collectAnnotations(type, annotationType, result, visited);
        return result;
    }

    private static <A extends Annotation> void collectAnnotations(
            Class<?> type,
            Class<A> annotationType,
            List<A> result,
            Set<Class<?>> visited) {
        if (!visited.add(type)) {
            return;
        }
        A direct = type.getDeclaredAnnotation(annotationType);
        if (direct != null) {
            result.add(direct);
        }
        for (Annotation annotation : type.getDeclaredAnnotations()) {
            Class<? extends Annotation> metaType = annotation.annotationType();
            if (metaType == annotationType
                    || metaType.getName().startsWith("java.lang.annotation")) {
                continue;
            }
            A meta = metaType.getDeclaredAnnotation(annotationType);
            if (meta != null) {
                result.add(meta);
            }
            for (Annotation nested : metaType.getDeclaredAnnotations()) {
                Class<? extends Annotation> nestedType = nested.annotationType();
                if (nestedType != annotationType
                        && !nestedType.getName().startsWith("java.lang.annotation")) {
                    collectAnnotations(nestedType, annotationType, result, visited);
                }
            }
        }
    }

    private static Set<String> discoverClassNames(ClassLoader classLoader)
            throws IOException, URISyntaxException {
        Set<String> classNames = new HashSet<>();
        Enumeration<URL> resources = classLoader.getResources(SCAN_PATH);
        while (resources.hasMoreElements()) {
            URL resource = resources.nextElement();
            if ("file".equals(resource.getProtocol())) {
                addDirectoryClassNames(classNames, Path.of(resource.toURI()));
            } else if ("jar".equals(resource.getProtocol())) {
                addJarClassNames(classNames, resource);
            } else {
                throw new IOException("Unsupported command-handler scan URL: " + resource);
            }
        }
        if (classNames.isEmpty()) {
            throw new IOException("No classes found under " + SCAN_PACKAGE);
        }
        return classNames;
    }

    private static void addDirectoryClassNames(Set<String> classNames, Path root) throws IOException {
        try (var paths = Files.walk(root)) {
            paths.filter(path -> path.toString().endsWith(".class"))
                    .forEach(path -> {
                        String relative = root.relativize(path).toString();
                        String className = SCAN_PACKAGE + "."
                                + relative.substring(0, relative.length() - ".class".length())
                                .replace(path.getFileSystem().getSeparator(), ".");
                        if (!className.endsWith("module-info")
                                && !className.endsWith("package-info")) {
                            classNames.add(className);
                        }
                    });
        }
    }

    private static void addJarClassNames(Set<String> classNames, URL resource)
            throws IOException {
        JarURLConnection connection = (JarURLConnection) resource.openConnection();
        connection.setUseCaches(false);
        try (JarFile jar = connection.getJarFile()) {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (name.startsWith(SCAN_PATH + "/") && name.endsWith(".class")
                        && !name.endsWith("module-info.class")
                        && !name.endsWith("package-info.class")) {
                    classNames.add(name.substring(0, name.length() - ".class".length())
                            .replace('/', '.'));
                }
            }
        }
    }

    private record Registration(CommandContext context, String commandName) {}
}
