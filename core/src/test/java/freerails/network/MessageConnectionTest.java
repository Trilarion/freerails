/*
 * FreeRails
 * Copyright (C) 2000-2026 The FreeRails Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package freerails.network;

import freerails.network.message.MessageToServer;
import freerails.network.message.RefreshGameListsCommandToServer;
import freerails.network.message.ShowMessageCommandToClient;
import freerails.util.TestUtils;
import freerails.util.net.Connection;
import freerails.util.net.Received;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the log-on handshake and the typed messages of {@link ConnectionToClient} and
 * {@link ConnectionToServer}.
 */
public class MessageConnectionTest {

    private static final Duration SHORT = Duration.ofMillis(100);

    private ServerSocket listener;
    private ExecutorService executor;
    private final List<AutoCloseable> opened = new ArrayList<>();

    /**
     * Opens a listening socket.
     * @throws Exception if the socket cannot be opened.
     */
    @BeforeEach
    protected void setUp() throws Exception {

        listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress());
        executor = Executors.newSingleThreadExecutor();
    }

    /**
     * Closes all connections and the listening socket.
     * @throws Exception if closing fails.
     */
    @AfterEach
    protected void tearDown() throws Exception {
        for (AutoCloseable closeable : opened) {
            closeable.close();
        }
        executor.shutdownNow();
        listener.close();

    }

    /**
     * Tests that a client logs on and that both sides then exchange messages of their direction.
     * @throws Exception if the connection fails.
     */
    @Test
    public void testLogOnAndMessages() throws Exception {
        Future<ConnectionToClient> accepted = executor.submit(() -> ConnectionToClient.accept(listener.accept()));
        ConnectionToServer client = open(ConnectionToServer.connect(address()));
        ConnectionToClient server = open(accepted.get(2, TimeUnit.SECONDS));

        Future<LogOnResponse> response = Executors.newVirtualThreadPerTaskExecutor()
                .submit(() -> client.logOn(new LogOnRequest("Name", "password")));
        assertEquals(new LogOnRequest("Name", "password"), server.awaitLogOnRequest());
        server.answerLogOn(LogOnResponse.success(false, "token"));
        assertTrue(response.get(2, TimeUnit.SECONDS).success());

        client.send(new RefreshGameListsCommandToServer());
        assertEquals(List.of(new RefreshGameListsCommandToServer()), awaitMessages(server));
        server.send(new ShowMessageCommandToClient("Hello"));
        assertEquals(new ShowMessageCommandToClient("Hello"), client.awaitMessage());
    }

    /**
     * Tests that the server side refuses a first message that is not a log-on request.
     * @throws Exception if the connection fails.
     */
    @Test
    public void testWrongFirstMessageFailsTheLogOn() throws Exception {
        Future<ConnectionToClient> accepted = executor.submit(() -> ConnectionToClient.accept(listener.accept()));
        Connection client = open(Connection.make(address(), NetworkLimits.MESSAGE_FILTER));
        ConnectionToClient server = open(accepted.get(2, TimeUnit.SECONDS));

        client.sendObject(new RefreshGameListsCommandToServer());

        IOException failure = TestUtils.assertThrows(IOException.class, () -> server.awaitLogOnRequest(SHORT));
        assertTrue(failure.getMessage().contains("LogOnRequest"), failure.getMessage());
    }

    /**
     * Tests that each side stops waiting for the other side's part of the log-on in time.
     * @throws Exception if the connection fails.
     */
    @Test
    public void testLogOnTimesOut() throws Exception {
        Future<ConnectionToClient> accepted = executor.submit(() -> ConnectionToClient.accept(listener.accept()));
        ConnectionToServer client = open(ConnectionToServer.connect(address()));
        ConnectionToClient server = open(accepted.get(2, TimeUnit.SECONDS));

        TestUtils.assertThrows(IOException.class, () -> server.awaitLogOnRequest(SHORT));
        TestUtils.assertThrows(IOException.class, () -> client.logOn(new LogOnRequest("Name", "password"), SHORT));
    }

    /**
     * Tests that each side drops what it receives that is not a message of its direction.
     * @throws Exception if the connection fails.
     */
    @Test
    public void testDropsWhatIsNotAMessageOfItsDirection() throws Exception {
        Future<Connection> accepted = executor.submit(() -> Connection.make(listener.accept(), NetworkLimits.MESSAGE_FILTER));
        Connection rawClient = open(Connection.make(address(), NetworkLimits.MESSAGE_FILTER));
        ConnectionToClient server = open(new ConnectionToClient(accepted.get(2, TimeUnit.SECONDS)));
        rawClient.sendObject("not a message");
        rawClient.sendObject(new ShowMessageCommandToClient("wrong direction"));
        rawClient.sendObject(new RefreshGameListsCommandToServer());
        assertEquals(List.of(new RefreshGameListsCommandToServer()), awaitMessages(server));

        accepted = executor.submit(() -> Connection.make(listener.accept(), NetworkLimits.MESSAGE_FILTER));
        ConnectionToServer client = open(new ConnectionToServer(Connection.make(address(), NetworkLimits.MESSAGE_FILTER)));
        Connection rawServer = open(accepted.get(2, TimeUnit.SECONDS));
        rawServer.sendObject("not a message");
        rawServer.sendObject(new RefreshGameListsCommandToServer());
        rawServer.sendObject(new ShowMessageCommandToClient("Hello"));
        assertEquals(new ShowMessageCommandToClient("Hello"), client.awaitMessage());
    }

    /**
     * Tests that many messages can wait in the client, which takes them only once per tick.
     * @throws Exception if the connection fails.
     */
    @Test
    public void testManyMessagesWaitInTheClient() throws Exception {
        Future<ConnectionToClient> accepted = executor.submit(() -> ConnectionToClient.accept(listener.accept()));
        ConnectionToServer client = open(ConnectionToServer.connect(address()));
        ConnectionToClient server = open(accepted.get(2, TimeUnit.SECONDS));
        int count = 500;
        for (int i = 0; i < count; i++) {
            server.send(new ShowMessageCommandToClient("Message " + i));
        }
        server.close();

        // The reader closes the connection once it has queued everything that was sent.
        long deadline = System.currentTimeMillis() + 5_000;
        while (client.isOpen() && System.currentTimeMillis() < deadline) {
            Thread.sleep(5);
        }
        assertFalse(client.isOpen());
        assertEquals(count, client.receivedMessages().size());
    }

    /**
     * Waits until the server side has received messages and returns them.
     *
     * @param server the server side
     * @return the received messages
     * @throws InterruptedException if interrupted while waiting
     */
    private static List<MessageToServer> awaitMessages(ConnectionToClient server) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5_000;
        while (System.currentTimeMillis() < deadline) {
            List<MessageToServer> messages = server.receivedMessages().stream().map(Received::message).toList();
            if (!messages.isEmpty()) {
                return messages;
            }
            Thread.sleep(10);
        }
        throw new AssertionError("No message received.");
    }

    /**
     * Remembers a connection to close it after the test.
     *
     * @param closeable the connection
     * @param <T> the type of the connection
     * @return the connection
     */
    private <T extends AutoCloseable> T open(T closeable) {
        opened.add(closeable);
        return closeable;
    }

    /**
     * Returns the address of the listening socket.
     *
     * @return the address
     */
    private InetSocketAddress address() {
        return new InetSocketAddress(InetAddress.getLoopbackAddress(), listener.getLocalPort());
    }
}
