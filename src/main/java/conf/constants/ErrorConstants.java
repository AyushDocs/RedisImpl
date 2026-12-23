package conf.constants;

public class ErrorConstants {
    public static final String ERROR_UNKNOWN_COMMAND = "-ERR unknown command '%s', with args beginning with: %s\r\n";
    public static final String ERROR_MISSING_ARGUMENT = "-ERR wrong number of arguments for '%s' command\r\n";

    public static final String ERROR_NOT_AN_INTEGER = "-ERR value is not an integer or out of range\r\n";
    public static final String ERROR_HASH_NOT_AN_INTEGER = "-ERR hash value is not an integer\r\n";

    public static final String ERROR_EXEC_WITHOUT_MULTI = "-ERR EXEC without MULTI\r\n";
    public static final String ERROR_DISCARD_WITHOUT_MULTI = "-ERR DISCARD without MULTI\r\n";
    public static final String ERROR_MULTI_NESTED = "-ERR MULTI calls can not be nested\r\n";
    public static final String ERROR_INVALID_CLIENT_STATE = "-ERR Command is not allowed in the current client state\r\n";

    public static final String ERROR_INVALID_STREAM_ENTRY_ID = "-ERR The ID specified in XADD is equal or smaller than the target stream top item\r\n";
    public static final String ERROR_ZERO_STREAM_ENTRY_ID = "-ERR The ID specified in XADD must be greater than 0-0\r\n";

    public static final String ERROR_INVALID_COMMAND_SUBSCRIBED_MODE = "-ERR Can't execute '%s': only (P|S)SUBSCRIBE / (P|S)UNSUBSCRIBE / PING / QUIT / RESET are allowed in this context\r\n";

    public static final String ERROR_WRONG_TYPE = "-WRONGTYPE Operation against a key holding the wrong kind of value\r\n";
    public static final String ERROR_INVALID_EXPIRE_TIME = "-ERR invalid expire time in '%s' command\r\n";
    public static final String ERROR_DB_INDEX_OUT_OF_RANGE = "-ERR DB index is out of range\r\n";

    public static final String ERROR_INVALID_COORDINATES = "-ERR invalid longitude,latitude pair %s,%s\r\n";

    public static final String RATE_LIMIT_ERROR = "-ERR rate limit exceeded\r\n";
    public static final String NO_PASSWORD_ERROR =
            "-ERR AUTH called without any password configured\r\n";
    public static final String WRONG_PASSWORD_ERROR =
            "-WRONGPASS invalid username-password pair\r\n";
    public static final String NOAUTH_ERROR =
            "-NOAUTH Authentication required.\r\n";

    // Private constructor to prevent instantiations
    private ErrorConstants() {}
}
