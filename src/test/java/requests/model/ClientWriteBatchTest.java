package requests.model;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Batched replies must flush during a long batch once the pending buffer
 * reaches its threshold, and the remainder at end-of-batch — a peer must
 * never have to wait for the next read batch to see a large reply.
 */
class ClientWriteBatchTest {

    @Test
    void batchedWritesFlushAtThresholdBeforeEndOfBatch() throws Exception {
        try (ServerSocketChannel server = ServerSocketChannel.open()) {
            server.bind(new InetSocketAddress("127.0.0.1", 0));
            int port = ((InetSocketAddress) server.getLocalAddress()).getPort();

            try (Socket peer = new Socket("127.0.0.1", port)) {
                SocketChannel accepted = server.accept();
                Client client = new Client(accepted);
                peer.setSoTimeout(600);
                InputStream in = peer.getInputStream();

                byte[] chunk = new byte[16 * 1024];
                Arrays.fill(chunk, (byte) 'x');

                client.beginWriteBatch();
                // 5 chunks = 80 KiB crosses the 64 KiB threshold mid-batch.
                for (int i = 0; i < 5; i++) {
                    client.write(chunk);
                }
                int flushedBeforeEnd = readAvailable(in, 128 * 1024);
                assertTrue(flushedBeforeEnd >= 64 * 1024,
                        "expected >=64 KiB flushed mid-batch, got " + flushedBeforeEnd);

                client.flushWriteBatch();
                int rest = readAvailable(in, 128 * 1024);
                assertEquals(80 * 1024, flushedBeforeEnd + rest);
                accepted.close();
            }
        }
    }

    @Test
    void smallBatchedWritesWaitForFlush() throws Exception {
        try (ServerSocketChannel server = ServerSocketChannel.open()) {
            server.bind(new InetSocketAddress("127.0.0.1", 0));
            int port = ((InetSocketAddress) server.getLocalAddress()).getPort();

            try (Socket peer = new Socket("127.0.0.1", port)) {
                SocketChannel accepted = server.accept();
                Client client = new Client(accepted);
                peer.setSoTimeout(400);

                client.beginWriteBatch();
                client.write("+OK\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                try {
                    peer.getInputStream().read();
                    throw new AssertionError("small batched reply leaked before flush");
                } catch (SocketTimeoutException expected) {
                    // still buffered, as intended
                }

                client.flushWriteBatch();
                byte[] got = peer.getInputStream().readNBytes(5);
                assertEquals("+OK\r\n", new String(got, java.nio.charset.StandardCharsets.UTF_8));
                accepted.close();
            }
        }
    }

    /** Reads until the socket goes quiet (short timeout) and returns the byte count. */
    private static int readAvailable(InputStream in, int max) throws IOException {
        byte[] buf = new byte[8192];
        int total = 0;
        try {
            while (total < max) {
                int n = in.read(buf, 0, Math.min(buf.length, max - total));
                if (n == -1) break;
                total += n;
            }
        } catch (SocketTimeoutException quiet) {
            // peer has nothing more buffered right now
        }
        return total;
    }
}
