package conf;

import conf.fsync.FsyncStrategy;
import conf.fsync.FsyncStrategyFactory;
import conf.ConfigurationConstants.ROLE;

/**
 * Fluent builder for creating {@link Configuration} instances.
 *
 * <p>Encapsulates the decision of which concrete subclass to instantiate
 * based on the configured role, so callers don't need to know about
 * {@link MasterConfiguration} or {@link SlaveConfiguration} directly.
 */
public class ConfigurationBuilder {

    private ROLE role = ConfigurationConstants.DEFAULT_ROLE;
    private Integer port = ConfigurationConstants.DEFAULT_PORT;
    private FsyncStrategy fsyncStrategy = FsyncStrategyFactory.everySec();
    private String masterHost;
    private Integer masterPort;

    public ConfigurationBuilder role(ROLE role) {
        this.role = role;
        return this;
    }

    public ROLE role() {
        return role;
    }

    public ConfigurationBuilder port(Integer port) {
        this.port = port;
        return this;
    }

    public ConfigurationBuilder fsyncStrategy(FsyncStrategy fsyncStrategy) {
        this.fsyncStrategy = fsyncStrategy;
        return this;
    }

    public ConfigurationBuilder masterHost(String masterHost) {
        this.masterHost = masterHost;
        return this;
    }

    public ConfigurationBuilder masterPort(Integer masterPort) {
        this.masterPort = masterPort;
        return this;
    }

    public Configuration build() {
        if (ROLE.SLAVE.equals(role)) {
            SlaveConfiguration conf = new SlaveConfiguration();
            conf.setRole(role);
            conf.setPort(port);
            conf.setMasterHost(masterHost);
            conf.setMasterPort(masterPort);
            return conf;
        }

        MasterConfiguration conf = new MasterConfiguration();
        conf.setRole(role);
        conf.setPort(port);
        conf.setFsyncStrategy(fsyncStrategy);
        return conf;
    }
}
