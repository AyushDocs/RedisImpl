package requests.chain;

import requests.Request;
import requests.model.Response;

import javax.validation.ConstraintViolation;
import javax.validation.Validation;
import javax.validation.Validator;
import java.io.IOException;
import java.util.Comparator;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public class ValidationHandlerChain extends AbstractRequestHandlerChain {
    private final Validator validator;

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
}
