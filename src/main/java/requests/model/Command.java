package requests.model;

import lombok.Data;
import lombok.RequiredArgsConstructor;

import java.util.Locale;
import java.util.Objects;

@Data
@RequiredArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public final class Command {
    public static final Command INVALID = new Command("");

    private final String name;

    public static Command of(String name) {
        Objects.requireNonNull(name, "name");
        String normalized = name.toUpperCase(Locale.ROOT);
        return normalized.isEmpty() ? INVALID : new Command(normalized);
    }

    public static Command getCommandByName(String name) {
        return of(name);
    }

    @Override
    public String toString() {
        return name.isEmpty() ? "INVALID" : name;
    }
}
