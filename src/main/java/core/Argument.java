package core;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public enum Argument {
        PORT("--port"),
        REPLICA_OF("--replicaof");

        private final String value;

        public static Argument getArgumentByValue(String value) {
            for (Argument arg : Argument.values()) {
                if (arg.getValue().equals(value)) {
                    return arg;
                }
            }

            throw new IllegalArgumentException("Invalid name");
        }

}
