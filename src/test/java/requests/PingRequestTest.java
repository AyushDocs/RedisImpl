package requests;

import org.junit.jupiter.api.Test;
import requests.model.Client;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static util.RespConstants.PONG_SIMPLE_STRING;

class PingRequestTest {
    @Test
    void shouldReturnPong() throws IOException {
        try (ServerSocketChannel server = ServerSocketChannel.open()) {
            server.bind(new InetSocketAddress("127.0.0.1", 0));
            try (SocketChannel clientChannel = SocketChannel.open(server.getLocalAddress());
                 SocketChannel serverChannel = server.accept()) {
                new PingRequest().execute(new Client(clientChannel));

                ByteBuffer response = ByteBuffer.allocate(64);
                serverChannel.read(response);
                response.flip();
                byte[] actual = new byte[response.remaining()];
                response.get(actual);
                assertArrayEquals(PONG_SIMPLE_STRING.getBytes(StandardCharsets.UTF_8), actual);
            }
        }
    }
}