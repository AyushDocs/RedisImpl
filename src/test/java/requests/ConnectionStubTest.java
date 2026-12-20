package requests;

import org.junit.jupiter.api.Test;
import requests.model.Client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** redis-cli connection handshake stubs: CLIENT / HELLO / SELECT / QUIT. */
class ConnectionStubTest {

    @Test
    void clientSetinfoAndFriendsAreAccepted() throws Exception {
        assertEquals("+OK\r\n", new ClientRequest("SETINFO").doExecute().getResponseAsStr());
        assertEquals("+OK\r\n", new ClientRequest("SETNAME").doExecute().getResponseAsStr());
        assertEquals(":1\r\n", new ClientRequest("ID").doExecute().getResponseAsStr());
        assertTrue(new ClientRequest("LIST").doExecute().getResponseAsStr().contains("id=1"));
        assertTrue(new ClientRequest("GETNAME").doExecute().getResponseAsStr().startsWith("$0"));
    }

    @Test
    void helloRespondsInResp2AndResp3() {
        String resp2 = new HelloRequest(null).doExecute().getResponseAsStr();
        assertTrue(resp2.startsWith("*14\r\n"), resp2);
        assertTrue(resp2.contains("redis"));

        String resp3 = new HelloRequest("3").doExecute().getResponseAsStr();
        assertTrue(resp3.startsWith("%7\r\n"), resp3);
    }

    @Test
    void selectOnlyDbZero() {
        assertEquals("+OK\r\n", new SelectRequest(0).doExecute().getResponseAsStr());
        assertTrue(new SelectRequest(2).doExecute().getResponseAsStr().startsWith("-ERR"));
    }

    @Test
    void pingWithMessageEchoesAsBulkString() throws Exception {
        RecordingClient client = new RecordingClient();
        new PingRequest("hello").execute(client);
        assertEquals("$5\r\nhello\r\n", client.output());
    }

    @Test
    void quitRepliesOkAndCloses() throws Exception {
        RecordingClient client = new RecordingClient();
        new QuitRequest().execute(client);
        assertEquals("+OK\r\n", client.output());
    }

    private static final class RecordingClient extends Client {
        private final List<String> writes = new ArrayList<>();

        private RecordingClient() {
            super(null);
        }

        @Override
        public void write(byte[] bytes) {
            writes.add(new String(bytes, StandardCharsets.UTF_8));
        }

        private String output() {
            return String.join("", writes);
        }
    }
}
