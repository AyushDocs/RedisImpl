package requests;

import java.util.List;

/**
 * Functional interface for creating a {@link Request} from parsed command items.
 *
 * <p>Implementations encapsulate the construction logic for a single command,
 * allowing factories to be built from a registry map instead of switch statements.
 */
@FunctionalInterface
public interface RequestCreator {

    /**
     * Creates a request from the parsed command items.
     *
     * @param items the RESP-parsed command arguments (items[0] is the command name)
     * @return a new Request instance
     */
    Request create(List<String> items);
}
