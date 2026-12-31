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

import freerails.io.scenario.ClasspathScenarioSource;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.MoveReceiver;
import freerails.network.LogOnRequest;
import freerails.network.LogOnResponse;
import freerails.network.NetworkLimits;
import freerails.network.message.SaveGameCommandToServer;
import freerails.server.simulation.GameSimulation;
import freerails.server.simulation.PlayerMessageReceiver;
import freerails.server.storage.GameData;
import freerails.util.net.Connection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests {@link ServerHost}.
 */
public class ServerHostTest {

    private static final InetSocketAddress ANY_LOOPBACK_PORT =
            new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);

    private GameServer server;
    private ServerHost host;

    /**
     * Creates a server and its host.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {

        server = new GameServer(new InMemoryGameStore(), new IdleSimulation());
        host = new ServerHost(server);
    }

    /**
     * Stops the host.
     * @throws Exception if the tear down operation fails.
     */
    @AfterEach
    protected void tearDown() throws Exception {
        host.close();

    }

    /**
     * Tests that a client can log on through the host, and that listening again on the same
     * address keeps the bound port.
     * @throws Exception if the client cannot connect.
     */
    @Test
    public void testClientLogsOnThroughTheHost() throws Exception {
        int port = host.listen(ANY_LOOPBACK_PORT);
        assertEquals(port, host.listen(ANY_LOOPBACK_PORT), "The same address keeps its socket.");

        try (Connection client = Connection.make(new InetSocketAddress(InetAddress.getLoopbackAddress(), port),
                NetworkLimits.MESSAGE_FILTER)) {
            client.sendObject(new LogOnRequest("Name"));
            assertTrue(((LogOnResponse) client.receiveObject()).success());
            assertEquals(List.of("Name"), server.getConnectedPlayerNames());
        }
    }

    /**
     * Tests that clients with an older, newer, or no version of the protocol are refused with a text
     * that says which side is older, and that they do not enter the lobby.
     * @throws Exception if a client cannot connect.
     */
    @Test
    public void testRefusesOtherProtocolVersions() throws Exception {
        int port = host.listen(ANY_LOOPBACK_PORT);
        for (int version : new int[] {0, NetworkLimits.PROTOCOL_VERSION - 1, NetworkLimits.PROTOCOL_VERSION + 1}) {
            try (Connection client = Connection.make(new InetSocketAddress(InetAddress.getLoopbackAddress(), port),
                    NetworkLimits.MESSAGE_FILTER)) {
                client.sendObject(new LogOnRequest("Name", null, null, version));
                LogOnResponse response = (LogOnResponse) client.receiveObject();
                assertFalse(response.success(), "Version " + version);
                assertEquals(NetworkLimits.PROTOCOL_VERSION, response.protocolVersion());
                assertTrue(response.message().contains(
                        version < NetworkLimits.PROTOCOL_VERSION ? "newer version" : "older version"),
                        response.message());
                assertEquals(List.of(), server.getConnectedPlayerNames());
            }
        }
    }

    /**
     * Tests that the host stops listening when it is closed.
     * @throws Exception if listening fails.
     */
    @Test
    public void testCloseStopsListening() throws Exception {
        int port = host.listen(ANY_LOOPBACK_PORT);
        host.close();

        try (Socket ignored = new Socket(InetAddress.getLoopbackAddress(), port)) {
            fail("Nobody should listen on the port any more.");
        } catch (IOException expected) {
            // expected
        }
    }

    /**
     * Tests that the host updates the server once updates are started.
     * @throws Exception if interrupted while waiting.
     */
    @Test
    public void testStartUpdatesUpdatesTheServer() throws Exception {
        CountDownLatch updated = new CountDownLatch(1);
        GameServer updatingServer = new GameServer(new InMemoryGameStore(),
                new IdleSimulation() {
                    @Override
                    public void update(UnmodifiableWorld world, MoveReceiver moveReceiver,
                                       PlayerMessageReceiver messageReceiver) {
                        updated.countDown();
                    }
                });
        updatingServer.newGame(new ClasspathScenarioSource().names().getFirst());
        try (ServerHost updatingHost = new ServerHost(updatingServer)) {
            updatingHost.startUpdates();
            assertTrue(updated.await(2, TimeUnit.SECONDS), "The server is updated.");
        }
    }

    /**
     * Tests that closing the host disconnects the clients.
     * @throws Exception if the client cannot connect.
     */
    @Test
    public void testCloseDisconnectsTheClients() throws Exception {
        int port = host.listen(ANY_LOOPBACK_PORT);
        try (Connection client = Connection.make(new InetSocketAddress(InetAddress.getLoopbackAddress(), port),
                NetworkLimits.MESSAGE_FILTER)) {
            client.sendObject(new LogOnRequest("Name"));
            assertTrue(((LogOnResponse) client.receiveObject()).success());

            host.close();

            long deadline = System.currentTimeMillis() + 5000;
            while (client.isOpen() && System.currentTimeMillis() < deadline) {
                Thread.sleep(10);
            }
            assertFalse(client.isOpen(), "The client is disconnected.");
            assertEquals(0, server.getNumberOpenConnections());
        }
    }

    /**
     * Tests that closing the host waits for a game that is being saved and does not interrupt it.
     * @throws Exception if the client cannot connect.
     */
    @Test
    public void testCloseWaitsForASave() throws Exception {
        CountDownLatch saving = new CountDownLatch(1);
        AtomicBoolean saved = new AtomicBoolean();
        InMemoryGameStore slowStore = new InMemoryGameStore() {
            @Override
            public void save(String name, GameData savedGame) {
                saving.countDown();
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    return;
                }
                super.save(name, savedGame);
                saved.set(true);
            }
        };
        GameServer savingServer = new GameServer(slowStore, new IdleSimulation(),
                "host token");
        savingServer.newGame(new ClasspathScenarioSource().names().getFirst());
        ServerHost savingHost = new ServerHost(savingServer);
        Connection client = null;
        try {
            savingHost.startUpdates();
            int port = savingHost.listen(ANY_LOOPBACK_PORT);
            client = Connection.make(new InetSocketAddress(InetAddress.getLoopbackAddress(), port),
                    NetworkLimits.MESSAGE_FILTER);
            client.sendObject(new LogOnRequest("Host", null, "host token"));
            assertTrue(((LogOnResponse) client.receiveObject()).success());
            client.sendObject(new SaveGameCommandToServer("game"));
            assertTrue(saving.await(5, TimeUnit.SECONDS), "The save has begun.");

            savingHost.close();

            assertTrue(saved.get(), "The game is saved when the host is closed.");
        } finally {
            savingHost.close();
            if (client != null) {
                client.close();
            }
        }
    }

    /**
     * Tests that a closed host does not listen or update again.
     * @throws IOException if listening fails.
     */
    @Test
    public void testAClosedHostCannotBeUsedAgain() throws IOException {
        host.close();
        try {
            host.listen(ANY_LOOPBACK_PORT);
            fail("A closed host must not listen.");
        } catch (IllegalStateException expected) {
            // expected
        }
        try {
            host.startUpdates();
            fail("A closed host must not update the server.");
        } catch (IllegalStateException expected) {
            // expected
        }
    }

    /** A simulation that makes no moves. */
    private static class IdleSimulation implements GameSimulation {

        /** Does nothing. */
        @Override
        public void update(UnmodifiableWorld world, MoveReceiver moveReceiver, PlayerMessageReceiver messageReceiver) {
        }

        /** Does nothing. */
        @Override
        public void restart() {
        }
    }
}
