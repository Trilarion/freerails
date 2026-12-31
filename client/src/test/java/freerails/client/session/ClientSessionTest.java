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

package freerails.client.session;

import freerails.client.i18n.Messages;
import freerails.io.scenario.ClasspathScenarioSource;
import freerails.model.MapFixtureFactory2;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.game.AddPlayerMove;
import freerails.network.AbstractFreerailsServerTestCase;
import freerails.network.ConnectionToClient;
import freerails.network.LogOnResponse;
import freerails.network.NetworkLimits;
import freerails.network.message.NoSeatCommandToClient;
import freerails.network.message.ResyncWorldCommandToClient;
import freerails.network.message.SetWorldCommandToClient;
import freerails.network.message.ShowMessageCommandToClient;
import freerails.server.GameServerInspector;
import freerails.util.TestUtils;
import freerails.util.concurrent.DirectExecutor;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests {@link ClientSession}: logging on, the worlds from the server, the local player, and what
 * the session tells its listeners.
 */
public class ClientSessionTest extends AbstractFreerailsServerTestCase {

    /**
     * Tests logging on, a refused second log-on with the same name, and the list of connected
     * players.
     */
    @Test
    public void testLogon() throws Exception {
        // Test 1 : connecting a client.
        assertEquals(0, GameServerInspector.openConnections(server), "No client connected yet.");

        ClientSession client = new ClientSession("name");
        RecordingListener clientEvents = listen(client);
        LogOnResponse response = client.connect(getIpAddress(), getPort(), null);
        assertTrue(response.success());
        assertEquals(1, GameServerInspector.openConnections(server));

        assertMapsAndSaveGamesReceived(client, clientEvents);
        assertConnectClientsEquals(client, clientEvents, List.of("name"));

        // Test 2 : a client that has already logged on.
        ClientSession client2 = new ClientSession("name");
        response = client2.connect(getIpAddress(), getPort(), null);
        assertFalse(response.success(), "The player is already logged on.");
        assertEquals(1, GameServerInspector.openConnections(server));

        // Test 3 : connecting a client.
        ClientSession client3 = new ClientSession("name3");
        RecordingListener client3Events = listen(client3);
        response = client3.connect(getIpAddress(), getPort(), null);
        assertTrue(response.success());
        assertEquals(2, GameServerInspector.openConnections(server));

        // read list of connected clients.
        assertConnectClientsEquals(client, clientEvents, Arrays.asList("name", "name3"));
        assertMapsAndSaveGamesReceived(client3, client3Events);
        assertConnectClientsEquals(client3, client3Events, Arrays.asList("name", "name3"));

        // Test 4 : disconnect the client from test 1.
        client.disconnect();
        Thread.sleep(50);
        assertEquals(1, GameServerInspector.openConnections(server));

        // The remaining client is told who is still connected.
        server.update();
        assertConnectClientsEquals(client3, client3Events, List.of("name3"));
    }

    /**
     * Tests that the client leaves a server with another version of the protocol, also if that server
     * let it in, as servers from before there was a version do, and says which side is older.
     */
    @Test
    public void testLeavesServersWithAnotherProtocolVersion() throws Exception {
        int own = NetworkLimits.PROTOCOL_VERSION;
        assertEquals(Messages.text("session.server_older"),
                answerOf(new LogOnResponse(true, true, null, "token", 0)));
        assertEquals(Messages.text("session.server_newer"),
                answerOf(new LogOnResponse(true, false, null, "token", own + 1)));
        assertEquals(Messages.text("session.server_newer"),
                answerOf(new LogOnResponse(false, false, "Refused in English.", null, own + 1)));
        assertEquals("Name taken.",
                answerOf(LogOnResponse.failure("Name taken.")), "Other refusals are shown as they are.");
    }

    /**
     * Lets a client log on to a server that gives a fixed answer.
     *
     * @param answer the server's answer
     * @return the message the client got with its failure
     */
    private static String answerOf(LogOnResponse answer) throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            CompletableFuture<Void> fakeServer = CompletableFuture.runAsync(() -> {
                try {
                    ConnectionToClient connection = ConnectionToClient.accept(listener.accept());
                    connection.awaitLogOnRequest();
                    connection.answerLogOn(answer);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
            ClientSession client = new ClientSession("name");
            LogOnResponse response = client.connect(
                    listener.getInetAddress().getHostAddress(), listener.getLocalPort(), null);
            fakeServer.get(5, TimeUnit.SECONDS);
            assertFalse(response.success());
            assertFalse(client.isHost());
            assertNull(client.getToken());
            return response.message();
        }
    }

    /**
     * Tests that the client gets its own copy of the server's world, with the local player.
     */
    @Test
    public void testSetWorldCommandDeliversIndependentCopy() throws Exception {
        ClientSession client = new ClientSession("name");
        RecordingListener listener = listen(client);
        LogOnResponse response = client.connect(getIpAddress(), getPort(), null);
        assertTrue(response.success());
        assertMapsAndSaveGamesReceived(client, listener);
        assertConnectClientsEquals(client, listener, List.of("name"));

        GameServerInspector.join(server, 0);
        server.newGame(new ClasspathScenarioSource().names().getFirst());
        UnmodifiableWorld serverWorld = GameServerInspector.world(server);

        receiveUntil(client, () -> !listener.events.isEmpty());

        World clientWorld = client.localWorld();
        assertNotSame(serverWorld, clientWorld);
        assertEquals(serverWorld, clientWorld);
        assertEquals("name", client.getPlayer().getName());
        assertEquals(List.of("world"), listener.events);

        // Changing the client's world must not change the server's world.
        int serverPlayers = serverWorld.getPlayers().size();
        new AddPlayerMove(new Player(serverPlayers, "other")).apply(clientWorld);
        assertEquals(serverPlayers + 1, clientWorld.getPlayers().size());
        assertEquals(serverPlayers, serverWorld.getPlayers().size());
    }

    /**
     * Tests that a move the server rejects makes the client ask once for the server's world,
     * which then replaces the client's world in place.
     */
    @Test
    public void testRejectedPrecommittedMoveResynchronizesWorld() throws Exception {
        ClientSession client = new ClientSession("name");
        RecordingListener listener = listen(client);
        LogOnResponse response = client.connect(getIpAddress(), getPort(), null);
        assertTrue(response.success());
        assertMapsAndSaveGamesReceived(client, listener);
        assertConnectClientsEquals(client, listener, List.of("name"));

        GameServerInspector.join(server, 0);
        server.newGame(new ClasspathScenarioSource().names().getFirst());
        updateUntil(client, () -> listener.events.contains("world"));
        UnmodifiableWorld view = client.getWorld();

        // Applicable locally, but the server refuses moves only it may make.
        World first = client.localWorld();
        int players = first.getPlayers().size();
        client.applyMove(new AddPlayerMove(new Player(players, "Intruder")));
        assertEquals(players + 1, first.getPlayers().size());

        updateUntil(client, () -> listener.events.contains("resync"));
        assertNotSame(first, client.localWorld());
        assertSame(view, client.getWorld(), "A resync keeps the world object.");
        assertEquals(players, client.getWorld().getPlayers().size());
        assertEquals(1, listener.rejections.size());
        assertTrue(listener.rejections.getFirst().contains("AddPlayerMove"), listener.rejections.getFirst());

        // The client asked only once, so no further world arrives.
        for (int i = 0; i < 20; i++) {
            server.update();
            client.update();
            Thread.sleep(10);
        }
        assertEquals(List.of("world", "resync"), listener.events);
    }

    /**
     * Tests that a new game installs another world object, while the server's world of the same
     * game replaces the current one in place.
     */
    @Test
    public void testNewGameReplacesWorldObjectAndResyncKeepsIt() {
        World world = MapFixtureFactory2.getCopy();
        String name = world.getPlayer(0).getName();
        ClientSession client = new ClientSession(name);
        RecordingListener listener = listen(client);

        client.processMessage(new SetWorldCommandToClient(world, 0));
        UnmodifiableWorld view = client.getWorld();
        client.processMessage(new ResyncWorldCommandToClient(MapFixtureFactory2.getCopy(), 0));
        assertSame(view, client.getWorld());
        client.processMessage(new SetWorldCommandToClient(MapFixtureFactory2.getCopy(), 0));

        assertNotSame(view, client.getWorld());
        assertEquals(List.of("world", "resync", "world"), listener.events);
        assertEquals(name, client.getPlayer().getName());
    }

    /**
     * Tests that a resynchronized world that does not fit the current one counts as a new game.
     */
    @Test
    public void testResyncOfAnotherGameRebuilds() {
        World world = MapFixtureFactory2.getCopy();
        Player player = world.getPlayer(0);
        ClientSession client = new ClientSession(player.getName());
        RecordingListener listener = listen(client);
        client.processMessage(new SetWorldCommandToClient(world, 0));
        UnmodifiableWorld view = client.getWorld();

        World other = new World.Builder().setMapSize(new IntPoint2D(5, 5)).setRules(world.getRules())
                .setTerrainTypes(new TreeSet<>(world.getTerrains())).build();
        new AddPlayerMove(player).apply(other);
        client.processMessage(new ResyncWorldCommandToClient(other, 0));

        assertNotSame(view, client.getWorld());
        assertEquals(List.of("world", "world"), listener.events);
    }

    /**
     * Tests that a world without the player of the receiver's seat is refused.
     */
    @Test
    public void testWorldWithoutLocalPlayerIsRefused() {
        ClientSession client = new ClientSession("nobody");
        RecordingListener listener = listen(client);

        TestUtils.assertThrows(IllegalStateException.class,
                () -> client.processMessage(new SetWorldCommandToClient(MapFixtureFactory2.getCopy(), 99)));

        assertNull(client.getWorld());
        assertEquals(List.of(), listener.events);
    }

    /**
     * Tests that a session needs a player name.
     */
    @Test
    public void testRejectsMissingPlayerName() {
        TestUtils.assertThrows(NullPointerException.class, () -> new ClientSession(null));
    }

    /**
     * Tests that messages from the server go to the listeners.
     */
    @Test
    public void testShowsMessages() {
        ClientSession client = new ClientSession("name");
        RecordingListener listener = listen(client);

        client.processMessage(new ShowMessageCommandToClient("Not built"));

        assertEquals(List.of("Not built"), listener.messages);
    }

    /**
     * Tests that the listeners hear that the player has no seat.
     */
    @Test
    public void testReportsALostSeat() throws Exception {
        ClientSession client = new ClientSession("name");
        List<String> reported = new ArrayList<>();
        client.subscribe(new SessionListener() {
            @Override
            public void seatLost(String message) {
                reported.add(message);
            }
        }, Runnable::run);

        client.processMessage(new NoSeatCommandToClient("No seat"));

        assertEquals(List.of("No seat"), reported);
    }

    /**
     * Tests which worlds can replace the current one in place.
     */
    @Test
    public void testCanReplaceInPlace() {
        World world = MapFixtureFactory2.getCopy();
        Player player = world.getPlayer(0);
        IntPoint2D size = world.getMapSize();
        IntPoint2D otherSize = new IntPoint2D(size.x() + 1, size.y());
        Player renamed = new Player(player.getId(), player.getName() + "2");

        assertTrue(ClientSession.canReplaceInPlace(world, player, MapFixtureFactory2.getCopy()));
        assertFalse(ClientSession.canReplaceInPlace(null, player, world));
        assertFalse(ClientSession.canReplaceInPlace(world, null, world));
        assertFalse(ClientSession.canReplaceInPlace(world, player, world(otherSize, List.of(player))));
        assertFalse(ClientSession.canReplaceInPlace(world, player, world(size, List.of())));
        assertFalse(ClientSession.canReplaceInPlace(world, player, world(size, List.of(renamed))));
        assertTrue(ClientSession.canReplaceInPlace(world, player, world(size, List.of(player))));
    }

    /**
     * Creates a world that only answers its map size and players.
     *
     * @param mapSize the map size
     * @param players the players
     * @return the world
     */
    private static UnmodifiableWorld world(IntPoint2D mapSize, Collection<Player> players) {
        return (UnmodifiableWorld) Proxy.newProxyInstance(UnmodifiableWorld.class.getClassLoader(),
                new Class<?>[]{UnmodifiableWorld.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getMapSize" -> mapSize;
                    case "getPlayers" -> players;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    /**
     * Subscribes a recording listener that is called on the calling thread.
     *
     * @param client the session
     * @return the listener
     */
    private static RecordingListener listen(ClientSession client) {
        RecordingListener listener = new RecordingListener();
        client.subscribe(listener, DirectExecutor.INSTANCE);
        return listener;
    }

    private void updateUntil(ClientSession client, BooleanSupplier condition) throws InterruptedException {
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

    private void assertConnectClientsEquals(ClientSession client, RecordingListener listener,
                                            List<String> expectedPlayerNames) throws InterruptedException {
        receiveUntil(client, () -> expectedPlayerNames.equals(listener.players));
    }

    private void assertMapsAndSaveGamesReceived(ClientSession client, RecordingListener listener)
            throws InterruptedException {
        receiveUntil(client, () -> listener.scenarios != null);

        assertEquals(new ClasspathScenarioSource().names(), listener.scenarios);
        assertNotNull(listener.savedGames);
    }

    private static void receiveUntil(ClientSession client, BooleanSupplier condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                fail("Timed out waiting for a message from the server.");
            }
            client.update();
            Thread.sleep(10);
        }
    }

    /**
     * Records what the session tells it: "world" for a new world and "resync" for a world
     * replaced in place, the rejections, and the messages.
     */
    private static final class RecordingListener implements SessionListener {
        private final List<String> events = new ArrayList<>();
        private final List<String> rejections = new ArrayList<>();
        private final List<String> messages = new ArrayList<>();
        private List<String> players = List.of();
        private List<String> scenarios;
        private List<String> savedGames;

        @Override
        public void gameListsChanged(List<String> scenarioNames, List<String> savedGameNames) {
            scenarios = scenarioNames;
            savedGames = savedGameNames;
        }

        @Override
        public void connectedPlayersChanged(List<String> playerNames, String hostName) {
            players = playerNames;
        }

        @Override
        public void worldInstalled(UnmodifiableWorld world, Player player, boolean resynchronized) {
            events.add(resynchronized ? "resync" : "world");
        }

        @Override
        public void moveRejected(String reason) {
            rejections.add(reason);
        }

        @Override
        public void serverMessage(String message) {
            messages.add(message);
        }
    }
}
