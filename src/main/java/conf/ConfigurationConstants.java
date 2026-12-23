package conf;

import conf.fsync.FSYNC_POLICY;
import core.Role;

public class ConfigurationConstants {
    public static final Role DEFAULT_ROLE = Role.MASTER;
    public static final Integer DEFAULT_PORT = 6379;

    public static final FSYNC_POLICY DEFAULT_FSYNC_POLICY = FSYNC_POLICY.EVERY_SEC;
    public static final String DATA_DIR = System.getenv().getOrDefault("DATA_DIR", "data");

    public static final String AOF_FILE_PATH = DATA_DIR + "/aof.txt";
    public static final String RDB_FILE_PATH = DATA_DIR + "/dump.rdb";

}
