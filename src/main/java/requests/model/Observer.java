package requests.model;

import java.io.IOException;

public interface Observer {
    void update(PubSubMessage message) throws IOException;
}
