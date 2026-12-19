package conf;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SlaveConfiguration extends Configuration {
    private String masterHost;
    private Integer masterPort;

    public SlaveConfiguration() {
        super();
    }
}
