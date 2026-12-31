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

package freerails.server;

import freerails.network.ConnectionToClient;
import freerails.network.NetworkLimits;
import freerails.network.message.ShowMessageCommandToClient;
import freerails.util.net.Connection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.io.Serializable;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.List;
import java.util.OptionalInt;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link ConnectedClients} with real loopback connections.
 */
public class ConnectedClientsTest {

    private static final int CLIENTS = 3;

    private ServerSocket listener;
    private ExecutorService executor;
    private final Connection[] clientSides = new Connection[CLIENTS];
    private final ConnectionToClient[] serverSides = new ConnectionToClient[CLIENTS];
    private ConnectedClients connected;

    /**
     * Opens the connections and adds them for the players 0, 1, and 2.
     * @throws Exception if a connection cannot be opened.
     */
    @BeforeEach
    protected void setUp() throws Exception {

        listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress());
        executor = Executors.newSingleThreadExecutor();
        connected = new ConnectedClients();
        for (int i = 0; i < CLIENTS; i++) {
            Future<ConnectionToClient> accepted = executor.submit(() -> ConnectionToClient.accept(listener.accept()));
            clientSides[i] = Connection.make(new InetSocketAddress(
                    InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
            serverSides[i] = accepted.get(2, TimeUnit.SECONDS);
            connected.add(i, serverSides[i]);
        }
    }

    /**
     * Closes the connections.
     * @throws Exception if closing fails.
     */
    @AfterEach
    protected void tearDown() throws Exception {
        for (int i = 0; i < CLIENTS; i++) {
            if (clientSides[i] != null) clientSides[i].close();
            if (serverSides[i] != null) serverSides[i].close();
        }
        executor.shutdownNow();
        listener.close();

    }

    /**
     * Tests that a connection is found by identity and is gone once removed.
     */
    @Test
    public void testUserIdOfAndRemove() {
        assertEquals(OptionalInt.of(1), connected.userIdOf(serverSides[1]));
        assertSame(serverSides[1], connected.remove(1));
        assertEquals(OptionalInt.empty(), connected.userIdOf(serverSides[1]));
        assertNull(connected.remove(1));
        assertTrue(serverSides[1].isOpen(), "Removing does not close the connection.");
        assertEquals(List.of(serverSides[0], serverSides[2]), connected.snapshot());
    }

    /**
     * Tests that a message goes to all but the excluded connection and that a failed connection is
     * reported rather than removed.
     * @throws Exception if the message does not arrive.
     */
    @Test
    public void testSendToAllReportsFailures() throws Exception {
        serverSides[2].close();
        assertEquals(2, connected.countOpen());

        List<Integer> failed = connected.sendToAll(new ShowMessageCommandToClient("Hello"), serverSides[1]);

        assertEquals(List.of(2), failed);
        assertEquals(3, connected.snapshot().size(), "The caller decides what happens to the player.");
        assertTrue(awaitMessage(clientSides[0]) instanceof ShowMessageCommandToClient);
        assertTrue(clientSides[1].getReceivedObjects().isEmpty(), "The excluded client gets nothing.");
    }

    /**
     * Tests that sending to one player reports a failed connection, and that a player without a
     * connection is not a failure.
     */
    @Test
    public void testSendTo() {
        assertTrue(connected.sendTo(0, new ShowMessageCommandToClient("Hello")));
        assertTrue(connected.sendTo(7, new ShowMessageCommandToClient("Hello")),
                "A player without a connection is no failure.");
        serverSides[0].close();
        assertFalse(connected.sendTo(0, new ShowMessageCommandToClient("Hello")));
    }

    /**
     * Tests that a message goes only to the listed users but the excluded connection, and that a
     * listed user without a connection is not a failure.
     *
     * @throws Exception if the message does not arrive
     */
    @Test
    public void testSendToEach() throws Exception {
        List<Integer> failed = connected.sendToEach(List.of(0, 1, 7), new ShowMessageCommandToClient("Hello"),
                serverSides[1]);

        assertEquals(List.of(), failed);
        assertTrue(awaitMessage(clientSides[0]) instanceof ShowMessageCommandToClient);
        assertTrue(clientSides[1].getReceivedObjects().isEmpty(), "The excluded client gets nothing.");
        assertTrue(clientSides[2].getReceivedObjects().isEmpty(), "An unlisted client gets nothing.");
    }

    /**
     * Waits for the first object a client receives.
     *
     * @param client the client side of a connection
     * @return the received object
     * @throws InterruptedException if interrupted while waiting
     */
    private static Serializable awaitMessage(Connection client) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 2_000;
        while (System.currentTimeMillis() < deadline) {
            List<Serializable> received = client.getReceivedObjects();
            if (!received.isEmpty()) {
                return received.getFirst();
            }
            Thread.sleep(10);
        }
        throw new AssertionError("Nothing received.");
    }
}
