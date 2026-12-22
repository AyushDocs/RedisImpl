package repository;

public enum ValueType {
    STRING("string"),
    LIST("list"),
    HASH("hash"),
    ZSET("zset"),
    STREAM("stream"),
    NONE("none");

    private final String wireName;

    ValueType(String wireName) {
        this.wireName = wireName;
    }

    public String wireName() {
        return wireName;
    }
}
