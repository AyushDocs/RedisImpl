package conf.fsync;

/**
 * Factory for creating {@link FsyncStrategy} instances.
 */
public class FsyncStrategyFactory {

    private FsyncStrategyFactory() {
        // utility class
    }

    public static FsyncStrategy always() {
        return new AlwaysFsyncStrategy();
    }

    public static FsyncStrategy everySec() {
        return new EverySecFsyncStrategy();
    }

    public static FsyncStrategy no() {
        return new NoFsyncStrategy();
    }

    /**
     * Creates a strategy from a policy name string.
     *
     * @param name policy name (ALWAYS, EVERY_SEC, NO)
     * @return the matching strategy, defaults to EVERY_SEC
     */
    public static FsyncStrategy from(String name) {
        if (name == null) {
            return everySec();
        }
        return switch (name.toUpperCase()) {
            case "ALWAYS" -> always();
            case "EVERY_SEC" -> everySec();
            case "NO" -> no();
            default -> everySec();
        };
    }
}
