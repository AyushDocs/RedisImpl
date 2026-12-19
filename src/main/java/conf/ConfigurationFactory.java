package conf;

import core.MasterServer;
import core.Server;
import core.SlaveServer;

public class ConfigurationFactory {
    public static Configuration getConfigurationFromArgs(String[] args) {
        ConfigurationBuilder builder = new ConfigurationBuilder();

        String masterHost = null;
        Integer masterPort = null;

        for (int i = 0; i < args.length; i += 2) {
            ConfigurationConstants.ARGUMENT arg = ConfigurationConstants.ARGUMENT.getArgumentByValue(args[i]);
            switch (arg) {
                case PORT -> builder.port(Integer.parseInt(args[i + 1]));
                case REPLICA_OF -> {
                    builder.role(ConfigurationConstants.ROLE.SLAVE);
                    String[] parts = args[i + 1].split(" ");
                    masterHost = parts[0];
                    masterPort = Integer.parseInt(parts[1]);
                }
            }
        }

        if (ConfigurationConstants.ROLE.SLAVE.equals(builder.role())) {
            builder.masterHost(masterHost);
            builder.masterPort(masterPort);
        }

        return builder.build();
    }

    public static Server getServerByConf(Configuration conf) {
        return conf.isMaster() ? new MasterServer(conf) : new SlaveServer(conf);
    }
}
