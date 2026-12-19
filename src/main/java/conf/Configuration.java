package conf;

import conf.fsync.FsyncStrategy;
import conf.fsync.FsyncStrategyFactory;
import conf.ConfigurationConstants.ROLE;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public abstract class Configuration {
    private ROLE role;
    private Integer port;
    private FsyncStrategy fsyncStrategy;

    public Configuration() {
        this.fsyncStrategy = FsyncStrategyFactory.everySec();
    }

    public boolean isMaster() {
        return ROLE.MASTER.equals(role);
    }
}
