import conf.Configuration;
import conf.ConfigurationManager;
import conf.ConfigurationFactory;
import core.Server;

public class App {

    public static void main(String[] args) {
        Configuration conf = ConfigurationFactory.getConfigurationFromArgs(args);

        ConfigurationManager configurationManager = ConfigurationManager.getInstance();
        configurationManager.loadConfiguration(conf);

        // Start server in separate thread
        Server server = ConfigurationFactory.getServerByConf(conf);
        server.start();
    }
}
