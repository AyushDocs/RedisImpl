package conf;

import conf.fsync.FsyncStrategy;
import conf.fsync.FsyncStrategyFactory;
import core.Role;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public abstract class Configuration {
    private Role role;
    private Integer port;
    private FsyncStrategy fsyncStrategy= FsyncStrategyFactory.everySec();

    public boolean isMaster() {
        return Role.MASTER.equals(role);
    }
}
