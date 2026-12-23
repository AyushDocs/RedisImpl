package conf;

import core.Argument;
import core.MasterServer;
import core.Role;
import core.Server;
import core.SlaveServer;

public class ConfigurationFactory {
    public static Configuration getConfigurationFromArgs(String[] args) {
        ConfigurationBuilder builder = new ConfigurationBuilder();

        String masterHost = null;
        Integer masterPort = null;

        for (int i = 0; i < args.length; i += 2) {
            Argument arg = Argument.getArgumentByValue(args[i]);
            switch (arg) {
                case PORT -> builder.port(Integer.parseInt(args[i + 1]));
                case REPLICA_OF -> {
                    builder.role(Role.SLAVE);
                    String[] parts = args[i + 1].split(" ");
                    masterHost = parts[0];
                    masterPort = Integer.parseInt(parts[1]);
                }
            }
        }

        if (Role.SLAVE.equals(builder.role())) {
            builder.masterHost(masterHost);
            builder.masterPort(masterPort);
        }

        return builder.build();
    }

    public static Server getServerByConf(Configuration conf) {
        return conf.isMaster() ? new MasterServer(conf) : new SlaveServer(conf);
    }
}
