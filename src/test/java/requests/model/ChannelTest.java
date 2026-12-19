package requests.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChannelTest {

    @Test
    void notifiesAttachedObserversAndStopsAfterDetach() {
        Channel channel = new Channel("updates");
        List<PubSubMessage> received = new ArrayList<>();
        Observer observer = received::add;

        channel.attach(observer);
        channel.notifyObservers("first");
        channel.detach(observer);
        channel.notifyObservers("second");

        assertEquals(1, received.size());
        assertEquals(new PubSubMessage("updates", "first"), received.get(0));
        assertEquals(0, channel.observerCount());
    }
}
