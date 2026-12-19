package core;

import conf.Configuration;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public abstract class Server extends Thread {
    protected final Configuration conf;

    public Server(Configuration conf) {
        this.conf = conf;
    }
}
