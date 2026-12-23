package conf;

import conf.fsync.FsyncStrategy;
import conf.fsync.FsyncStrategyFactory;
import core.Role;

public class ConfigurationBuilder {

    private Role role = ConfigurationConstants.DEFAULT_ROLE;
    private Integer port = ConfigurationConstants.DEFAULT_PORT;
    private FsyncStrategy fsyncStrategy = FsyncStrategyFactory.everySec();
    private String masterHost;
    private Integer masterPort;

    public ConfigurationBuilder role(Role role) {
        this.role = role;
        return this;
    }

    public Role role() {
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
        if (Role.SLAVE.equals(role)) {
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
