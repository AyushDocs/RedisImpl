package conf;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class ConfigurationManager {
    private static ConfigurationManager configurationManager= new ConfigurationManager();
    private static Configuration conf;


    public static ConfigurationManager getInstance() {
        return configurationManager;
    }

    public void loadConfiguration(Configuration configuration) {
        conf = configuration;
    }

    public Configuration getConfiguration() {
        return conf;
    }
}
