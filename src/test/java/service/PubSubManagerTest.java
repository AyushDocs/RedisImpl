package service;

import org.junit.jupiter.api.Test;
import requests.model.Client;
import requests.model.PubSubMessage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PubSubManagerTest {

    @Test
    void disconnectDetachesClientAndRemovesItsIdleChannel() {
        PubSubManager manager = new PubSubManager();
        RecordingClient client = new RecordingClient(false);

        manager.subscribe("events", client);
        manager.subscribe("metrics", client);
        assertTrue(client.inSubscribedMode());
        assertEquals(1, manager.getSubscriberCount("events"));
        assertEquals(1, manager.getSubscriberCount("metrics"));

        manager.disconnect(client);
        manager.publish("events", "after-disconnect");
        manager.publish("metrics", "after-disconnect");

        assertFalse(client.inSubscribedMode());
        assertTrue(client.messages.isEmpty());
        assertEquals(0, manager.getSubscriberCount("events"));
        assertEquals(0, manager.getSubscriberCount("metrics"));
    }

    @Test
    void deliversOnlyLiveMessagesToExactChannelSubscribers() {
        PubSubManager manager = new PubSubManager();
        RecordingClient client = new RecordingClient(false);

        manager.publish("events", "before-subscribe");
        manager.subscribe("events", client);
        manager.publish("events*", "other-channel");
        manager.publish("events", "live");

        assertEquals(1, client.messages.size());
        assertTrue(client.messages.get(0).contains("live"));
    }

    @Test
    void failedDeliveryDetachesClient() {
        PubSubManager manager = new PubSubManager();
        RecordingClient client = new RecordingClient(true);
        manager.subscribe("events", client);

        manager.publish("events", "unreachable");

        assertFalse(client.inSubscribedMode());
        assertEquals(0, manager.getSubscriberCount("events"));
    }

    private static final class RecordingClient extends Client {
        private final boolean failWrites;
        private final List<String> messages = new ArrayList<>();

        private RecordingClient(boolean failWrites) {
            super(null);
            this.failWrites = failWrites;
        }

        @Override
        public void write(byte[] bytes) throws IOException {
            if (failWrites) {
                throw new IOException("disconnected");
            }
            messages.add(new String(bytes, StandardCharsets.UTF_8));
        }
    }
}
