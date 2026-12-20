package requests.model;

public enum Command {
    AUTH("AUTH"),
    PING("PING"),
    ECHO("ECHO"),
    INFO("INFO"),
    TYPE("TYPE"),
    QUIT("QUIT"),
    HELLO("HELLO"),
    CLIENT("CLIENT"),
    SELECT("SELECT"),

    SET("SET"),
    GET("GET"),
    DEL("DEL"),
    INCR("INCR"),
    INCRBY("INCRBY"),
    DECRBY("DECRBY"),
    APPEND("APPEND"),
    STRLEN("STRLEN"),
    MGET("MGET"),
    MSET("MSET"),

    EXISTS("EXISTS"),
    KEYS("KEYS"),
    FLUSHALL("FLUSHALL"),
    FLUSHDB("FLUSHDB"),
    TTL("TTL"),
    PTTL("PTTL"),
    EXPIRE("EXPIRE"),
    PEXPIRE("PEXPIRE"),
    PERSIST("PERSIST"),

    RPUSH("RPUSH"),
    LPUSH("LPUSH"),
    LLEN("LLEN"),
    LPOP("LPOP"),
    LRANGE("LRANGE"),
    BLPOP("BLPOP"),

    REPLCONF("REPLCONF"),
    PSYNC("PSYNC"),

    MULTI("MULTI"),
    EXEC("EXEC"),
    DISCARD("DISCARD"),

    HSET("HSET"),
    HSETNX("HSETNX"),
    HGET("HGET"),
    HMGET("HMGET"),
    HGETALL("HGETALL"),
    HKEYS("HKEYS"),
    HVALS("HVALS"),
    HEXISTS("HEXISTS"),
    HLEN("HLEN"),
    HDEL("HDEL"),
    HINCRBY("HINCRBY"),

    XADD("XADD"),
    XRANGE("XRANGE"),
    XREAD("XREAD"),

    ZADD("ZADD"),
    ZREM("ZREM"),
    ZRANK("ZRANK"),
    ZCARD("ZCARD"),
    ZSCORE("ZSCORE"),
    ZRANGE("ZRANGE"),

    SUBSCRIBE("SUBSCRIBE"),
    UNSUBSCRIBE("UNSUBSCRIBE"),
    PUBLISH("PUBLISH"),

    GEOADD("GEOADD"),
    GEOPOS("GEOPOS"),
    GEODIST("GEODIST"),

    COMMAND("COMMAND"),
    INVALID("");

    private final String name;

    Command(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public static Command getCommandByName(String name) {
        for (Command command : Command.values()) {
            if (command.getName().equals(name)) {
                return command;
            }
        }

        return INVALID;
    }
}
