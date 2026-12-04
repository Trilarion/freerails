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

package freerails.client;

import freerails.io.scenario.ClasspathScenarioSource;
import freerails.model.player.Player;
import freerails.model.world.World;
import freerails.move.game.AddPlayerMove;
import freerails.network.AbstractFreerailsServerTestCase;
import freerails.network.LogOnResponse;
import freerails.network.message.ShowMessageCommandToClient;
import freerails.network.message.SetGameListsCommandToClient;
import freerails.network.message.SetWorldCommandToClient;
import freerails.server.FullServerGameModel;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;


/**
 * Tests FreerailsClient with a network server.
 */
public class FreerailsClientTest extends AbstractFreerailsServerTestCase {

    /**
     * Tests logon behavior.
     */
    public void testLogon() {
        try {
            // Test 1 : connecting a client.
            assertEquals("No client connected yet.", 0, server.getNumberOpenConnections());

            FreerailsClient client = new FreerailsClient();
            LogOnResponse response = client.connect(getIpAddress(), getPort(),"name", "password");
            assertTrue(response.success());
            assertEquals(1, server.getNumberOpenConnections());

            assertMapsAndSaveGamesReceived(client);
            assertConnectClientsEquals(client, Arrays.asList("name"));

            // Test 2 : a client that has already logged on.
            FreerailsClient client2 = new FreerailsClient();
            response = client2.connect(getIpAddress(), getPort(), "name","password");
            assertFalse("The player is already logged on.", response.success());
            assertEquals(1, server.getNumberOpenConnections());

            // Test 3 : connecting a client.
            FreerailsClient client3 = new FreerailsClient();
            response = client3.connect(getIpAddress(), getPort(), "name3","password");
            assertTrue(response.success());
            assertEquals(2, server.getNumberOpenConnections());

            // read list of connected clients.
            assertConnectClientsEquals(client, Arrays.asList("name", "name3"));
            assertMapsAndSaveGamesReceived(client3);
            assertConnectClientsEquals(client3, Arrays.asList("name", "name3"));

            // Test 4 : disconnect the client from test 1.
            client.disconnect();
            Thread.sleep(50);
            assertEquals(1, server.getNumberOpenConnections());

            // The remaining client is told who is still connected.
            server.update();
            assertConnectClientsEquals(client3, Arrays.asList("name3"));
        } catch (Exception e) {
            fail();
        }
    }

    /**
     * Tests that a world sent over the network arrives as an equal but
     * independent copy, so the server does not need to copy it defensively.
     * @throws Exception if the test fails.
     */
    public void testSetWorldCommandDeliversIndependentCopy() throws Exception {
        FreerailsClient client = new FreerailsClient();
        LogOnResponse response = client.connect(getIpAddress(), getPort(), "name", "password");
        assertTrue(response.success());
        assertMapsAndSaveGamesReceived(client);
        assertConnectClientsEquals(client, Arrays.asList("name"));

        FullServerGameModel serverGameModel = new FullServerGameModel();
        server.setServerGameModel(serverGameModel);
        server.newGame(new ClasspathScenarioSource().getAvailableScenarioNames()[0]);
        World serverWorld = serverGameModel.getWorld();

        Serializable message = client.read();
        assertTrue(message instanceof SetWorldCommandToClient);
        client.processMessage(message);

        World clientWorld = client.getWorld();
        assertNotSame(serverWorld, clientWorld);
        assertEquals(serverWorld, clientWorld);

        // Changing the client's world must not change the server's world.
        int serverPlayers = serverWorld.getPlayers().size();
        new AddPlayerMove(new Player(serverPlayers, "other")).apply(clientWorld);
        assertEquals(serverPlayers + 1, clientWorld.getPlayers().size());
        assertEquals(serverPlayers, serverWorld.getPlayers().size());
    }

    /**
     * Tests that a client whose pre-committed move the server rejects asks for the server's world
     * once, and replaces its own world with it as a resync of the same game.
     * @throws Exception if the test fails.
     */
    public void testRejectedPrecommittedMoveResynchronizesWorld() throws Exception {
        WorldCountingClient client = new WorldCountingClient();
        LogOnResponse response = client.connect(getIpAddress(), getPort(), "name", "password");
        assertTrue(response.success());
        assertMapsAndSaveGamesReceived(client);
        assertConnectClientsEquals(client, Arrays.asList("name"));

        server.setServerGameModel(new FullServerGameModel());
        server.newGame(new ClasspathScenarioSource().getAvailableScenarioNames()[0]);
        updateUntil(client, () -> client.worlds == 1);

        // Applicable locally, but the server refuses moves only it may make.
        World first = client.getWorld();
        int players = first.getPlayers().size();
        client.process(new AddPlayerMove(new Player(players, "Intruder")));
        assertEquals(players + 1, first.getPlayers().size());

        updateUntil(client, () -> client.resyncs == 1);
        World resynchronized = client.getWorld();
        assertNotSame(first, resynchronized);
        assertEquals(players, resynchronized.getPlayers().size());
        assertEquals(1, client.rejections.size());
        assertTrue(client.rejections.get(0), client.rejections.get(0).contains("AddPlayerMove"));

        // The client asked only once, so no further world arrives.
        for (int i = 0; i < 20; i++) {
            server.update();
            client.update();
            Thread.sleep(10);
        }
        assertEquals(1, client.resyncs);
        assertEquals("A resync is not a new world.", 1, client.worlds);
    }

    /**
     * Updates the server and the client until a condition holds.
     *
     * @param client the client to update
     * @param condition the condition to wait for
     * @throws InterruptedException if interrupted while waiting
     */
    private void updateUntil(FreerailsClient client, BooleanSupplier condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                fail("Timed out waiting for the client.");
            }
            server.update();
            client.update();
            Thread.sleep(10);
        }
    }

    /**
     * Tests that a message command from the server is shown to the player, and that a message that
     * is not part of the protocol is ignored.
     */
    public void testShowsMessagesAndIgnoresUnknownMessages() {
        List<String> shown = new ArrayList<>();
        FreerailsClient client = new FreerailsClient() {
            @Override
            protected void showMessage(String message) {
                shown.add(message);
            }
        };

        client.processMessage(new ShowMessageCommandToClient("Not built"));
        client.processMessage("not a message");

        assertEquals(List.of("Not built"), shown);
    }

    /** Counts the new and the resynchronized worlds the client installs, and records rejections. */
    private static final class WorldCountingClient extends FreerailsClient {
        private int worlds;
        private int resyncs;
        private final List<String> rejections = new ArrayList<>();

        @Override
        protected void moveRejected(String reason) {
            rejections.add(reason);
        }

        @Override
        protected void newWorld(World world) {
            worlds++;
        }

        @Override
        protected void worldResynchronized(World world) {
            resyncs++;
        }
    }

    /**
     * Asserts connect clients equals.
     * @param client the client to use in the test.
     * @param expectedPlayerNames the expected player names to use in the test.
     */
    private void assertConnectClientsEquals(FreerailsClient client, List<String> expectedPlayerNames) {
        Serializable message = client.read();
        client.processMessage(message);

        assertEquals(expectedPlayerNames, client.getConnectedPlayerNames());
    }

    /**
     * Asserts that the client received the scenario and saved-game lists.
     * @param client the client to use in the test.
     */
    private void assertMapsAndSaveGamesReceived(FreerailsClient client) {
        // The server sends both lists in one command.
        Serializable message = client.read();
        assertTrue(message instanceof SetGameListsCommandToClient);
        client.processMessage(message);

        assertEquals(List.of(new ClasspathScenarioSource().getAvailableScenarioNames()), client.getScenarioNames());
        assertNotNull(client.getSavedGameNames());
    }
}