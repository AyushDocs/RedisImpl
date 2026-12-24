package requests.chain;

import requests.Request;
import requests.model.Response;

import javax.validation.ConstraintViolation;
import javax.validation.Validation;
import javax.validation.Validator;
import javax.validation.constraints.NotNull;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class ValidationHandlerChain extends AbstractRequestHandlerChain {
    private final Validator validator;
    private final ConcurrentHashMap<Class<?>, Plan> plans = new ConcurrentHashMap<>();

    /** Cached per-class validation strategy: fast @NotNull field checks, or full Bean Validation. */
    private record Plan(boolean fullValidation, List<Field> notNullFields) {}

    public ValidationHandlerChain() {
        this(Validation.buildDefaultValidatorFactory().getValidator());
    }

    public ValidationHandlerChain(Validator validator) {
        this.validator = validator;
    }

    @Override
    public boolean doFilter(Request request, Response response, Next next) throws IOException {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(request.getCommand(), "request command");

        Plan plan = plans.computeIfAbsent(request.getClass(), ValidationHandlerChain::planFor);
        if (plan.fullValidation()) {
            return doFullValidation(request, response, next);
        }
        // Fast path: every constraint on this class is a field-level @NotNull
        // (the only constraint used by request types), so check those fields
        // directly instead of building a Bean Validation context per request.
        // Violations are reported in the same format as the full path below.
        List<String> violations = null;
        for (Field field : plan.notNullFields()) {
            Object value;
            try {
                value = field.get(request);
            } catch (IllegalAccessException e) {
                return doFullValidation(request, response, next);
            }
            if (value == null) {
                if (violations == null) {
                    violations = new ArrayList<>();
                }
                violations.add(field.getName() + ": must not be null");
            }
        }
        if (violations != null) {
            violations.sort(Comparator.naturalOrder());
            response.setResponse("-ERR " + String.join("; ", violations) + "\r\n");
            return true;
        }

        return passToNext(request, response, next);
    }

    private boolean doFullValidation(Request request, Response response, Next next) throws IOException {
        Set<ConstraintViolation<Request>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String message = violations.stream()
                    .sorted(Comparator.comparing(v -> v.getPropertyPath().toString()))
                    .map(ValidationHandlerChain::formatViolation)
                    .collect(Collectors.joining("; "));
            response.setResponse("-ERR " + message + "\r\n");
            return true;
        }

        return passToNext(request, response, next);
    }

    private static String formatViolation(ConstraintViolation<?> violation) {
        String path = violation.getPropertyPath().toString();
        return path.isEmpty() ? violation.getMessage() : path + ": " + violation.getMessage();
    }

    /**
     * Builds the plan for a request class. Unless every Bean Validation
     * constraint in the class hierarchy is a field-level {@code @NotNull},
     * the plan falls back to full validation, preserving existing behavior
     * for any future constraint types, methods, or cascading (@Valid).
     */
    private static Plan planFor(Class<?> type) {
        List<Field> notNullFields = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            if (hasNonNotNullConstraint(current.getAnnotations())) {
                return new Plan(true, List.of());
            }
            for (Field field : current.getDeclaredFields()) {
                if (hasNonNotNullConstraint(field.getAnnotations())) {
                    return new Plan(true, List.of());
                }
                if (field.isAnnotationPresent(NotNull.class)) {
                    field.setAccessible(true);
                    notNullFields.add(field);
                }
            }
            for (Method method : current.getDeclaredMethods()) {
                // Any constraint on a method (including @NotNull on a getter,
                // which the field fast path cannot check) uses full validation.
                if (method.getAnnotations().length > 0
                        || method.getParameterAnnotations().length > 0) {
                    if (hasConstraintAnnotation(method.getAnnotations())
                            || hasConstraintAnnotation(method.getParameterAnnotations())) {
                        return new Plan(true, List.of());
                    }
                }
            }
        }
        return new Plan(false, List.copyOf(notNullFields));
    }

    private static boolean hasConstraintAnnotation(Annotation[] annotations) {
        for (Annotation annotation : annotations) {
            if (annotation.annotationType().getName().startsWith("javax.validation.")) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasConstraintAnnotation(Annotation[][] annotations) {
        for (Annotation[] parameter : annotations) {
            if (hasConstraintAnnotation(parameter)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasNonNotNullConstraint(Annotation[] annotations) {
        for (Annotation annotation : annotations) {
            String name = annotation.annotationType().getName();
            if (name.startsWith("javax.validation.") && !"javax.validation.constraints.NotNull".equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasNonNotNullConstraint(Annotation[][] annotations) {
        for (Annotation[] parameter : annotations) {
            if (hasNonNotNullConstraint(parameter)) {
                return true;
            }
        }
        return false;
    }
}
