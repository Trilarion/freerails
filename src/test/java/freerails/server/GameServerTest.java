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
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.player.Player;
import freerails.model.scenario.ScenarioData;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.game.AddPlayerMove;
import freerails.move.finance.AddTransactionMove;
import freerails.move.MoveReceiver;
import freerails.move.MoveStatus;
import freerails.move.game.ChangeGameSpeedMove;
import freerails.move.generator.BuildStationMoveGenerator;
import freerails.move.generator.IssueBondMoveGenerator;
import freerails.network.message.MoveGeneratorToServer;
import freerails.network.message.MoveReplyToClient;
import freerails.network.message.MoveToServer;
import freerails.network.message.CommandToClient;
import freerails.network.message.NewGameCommandToServer;
import freerails.network.message.NoSeatCommandToClient;
import freerails.network.message.RefreshGameListsCommandToServer;
import freerails.network.message.ResyncWorldCommandToClient;
import freerails.network.message.RequestWorldCommandToServer;
import freerails.network.message.SetGameListsCommandToClient;
import freerails.network.message.SetWorldCommandToClient;
import freerails.network.message.ShowMessageCommandToClient;
import freerails.model.simulation.Speed;
import freerails.util.geometry.IntPoint2D;
import freerails.server.storage.ScenarioSource;
import freerails.server.simulation.GameSimulation;
import freerails.server.simulation.PlayerMessageReceiver;
import freerails.util.net.Connection;
import freerails.model.economy.EconomyConstants;
import freerails.network.ConnectionToClient;
import freerails.network.LogOnRequest;
import freerails.network.LogOnResponse;
import freerails.util.TestUtils;
import freerails.network.NetworkLimits;
import junit.framework.TestCase;

import java.io.IOException;
import java.io.Serializable;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.List;
import java.util.OptionalInt;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tests the {@link GameServer}.
 */
public class GameServerTest extends TestCase {

    private static final String HOST_TOKEN = "host-token";

    private GameServer server;
    private InMemorySavedGameStore savedGameStore;
    private TrackingSimulation simulation;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        savedGameStore = new InMemorySavedGameStore();
        simulation = new TrackingSimulation();
        server = new GameServer(new ClasspathScenarioSource(), savedGameStore, simulation, HOST_TOKEN);
    }

    /**
     * Tests that logging on enters the lobby, that a new game seats every logged-on user with the
     * host first, and that a user who logs on during a game stays without a seat. The seat rules
     * themselves are tested in {@link LobbyTest}.
     */
    public void testLogOnEntersTheLobbyAndNewGameSeatsEveryone() {
        int guest = server.logOn(new LogOnRequest("Guest", "guest")).userId();
        int host = server.logOn(new LogOnRequest("Host", "host", HOST_TOKEN)).userId();

        server.newGame(new ClasspathScenarioSource().names().getFirst());
        assertEquals(List.of("Host", "Guest"), server.getPlayerNames());
        assertEquals(OptionalInt.of(0), server.seatOf(host));
        assertEquals(OptionalInt.of(1), server.seatOf(guest));

        int late = server.logOn(new LogOnRequest("Late", "late")).userId();
        assertEquals(List.of("Guest", "Host", "Late"), server.getConnectedPlayerNames());
        assertEquals("A late user has no seat.", OptionalInt.empty(), server.seatOf(late));

        server.disconnectUser(guest);
        assertFalse("Wrong password for a free seat.", server.logOn(new LogOnRequest("Guest", "wrong")).success());
        int back = server.logOn(new LogOnRequest("Guest", "guest")).userId();
        assertEquals("A player takes their seat again.", OptionalInt.of(1), server.seatOf(back));
    }

    /**
     * Tests that the simulation runs only while a game is in progress and restarts its timing with
     * each new or loaded game.
     * @throws Exception if saving or loading the game fails.
     */
    public void testSimulationRunsOnlyDuringAGame() throws Exception {
        assertTrue(server.logOn(new LogOnRequest("Name", "password")).success());
        server.update();
        assertEquals("No game, no simulation.", 0, simulation.updateCount.get());
        assertNull(server.getWorld());

        server.newGame(new ClasspathScenarioSource().names().getFirst());
        assertEquals(1, simulation.restartCount.get());
        server.update();
        assertEquals(1, simulation.updateCount.get());

        server.saveGame("game");
        server.loadGame("game");
        assertEquals(2, simulation.restartCount.get());
    }

    /**
     * Tests that saving without a game in progress fails instead of saving nothing.
     */
    public void testSaveGameNeedsAGame() {
        try {
            server.saveGame("game");
            fail("There is no game to save.");
        } catch (IllegalStateException | IOException expected) {
            assertTrue(savedGameStore.names().isEmpty());
        }
    }

    /**
     * Tests that a new game has a player, with starting money, for each logged-on user.
     */
    public void testNewGameHasAPlayerPerUser() {
        assertTrue(server.logOn(new LogOnRequest("Name", "password")).success());
        assertTrue(server.logOn(new LogOnRequest("Name2", "password2")).success());
        server.newGame(new ClasspathScenarioSource().names().getFirst());

        UnmodifiableWorld world = server.getWorld();
        assertEquals(2, world.getPlayers().size());
        assertEquals("Name", world.getPlayer(0).getName());
        assertEquals("Name2", world.getPlayer(1).getName());
        assertTrue(world.getCurrentBalance(world.getPlayer(1)).amount() > 0);
    }

    /**
     * Tests that loading a game restores the saved players and their passwords, seats the
     * logged-on users with a saved name and password, and keeps the others logged on without a
     * seat.
     * @throws Exception if loading the game fails.
     */
    public void testLoadGameSeatsUsersByName() throws Exception {
        LogOnRequest first = new LogOnRequest("Name", "password");
        LogOnRequest second = new LogOnRequest("Name2", "password2");
        assertTrue(server.logOn(first).success());
        assertTrue(server.logOn(second).success());
        server.newGame(new ClasspathScenarioSource().names().getFirst());
        server.saveGame("game");

        GameServer otherServer = new GameServer(new ClasspathScenarioSource(), savedGameStore, new TrackingSimulation());
        int name2 = otherServer.logOn(second).userId();
        int other = otherServer.logOn(new LogOnRequest("Other", "other")).userId();
        otherServer.loadGame("game");

        assertEquals(2, otherServer.getWorld().getPlayers().size());
        assertEquals(List.of("Name", "Name2"), otherServer.getPlayerNames());
        assertEquals(OptionalInt.of(1), otherServer.seatOf(name2));
        assertEquals("Other stays logged on without a seat.", OptionalInt.empty(), otherServer.seatOf(other));
        assertEquals(List.of("Name2", "Other"), otherServer.getConnectedPlayerNames());
        assertFalse("Wrong password.", otherServer.logOn(new LogOnRequest("Name", "wrong")).success());
        int name = otherServer.logOn(first).userId();
        assertEquals(OptionalInt.of(0), otherServer.seatOf(name));
    }

    /**
     * Tests that the host prepares a saved game, that users claim its seats by password, and that
     * loading it gives each claimed seat to its claimer, whatever their name.
     * @throws Exception if loading the game fails.
     */
    public void testPreparedGameSeatsTheClaimers() throws Exception {
        assertTrue(server.logOn(new LogOnRequest("Alice", "a")).success());
        assertTrue(server.logOn(new LogOnRequest("Bob", "b")).success());
        assertTrue(server.logOn(new LogOnRequest("Carol", "c")).success());
        server.newGame(new ClasspathScenarioSource().names().getFirst());
        server.saveGame("game");

        GameServer otherServer = new GameServer(new ClasspathScenarioSource(), savedGameStore, new TrackingSimulation(), HOST_TOKEN);
        int host = otherServer.logOn(new LogOnRequest("Host", "a", HOST_TOKEN)).userId();
        int dave = otherServer.logOn(new LogOnRequest("Dave", "c")).userId();
        int eve = otherServer.logOn(new LogOnRequest("Eve", "x")).userId();
        int bob = otherServer.logOn(new LogOnRequest("Bob", "b")).userId();
        otherServer.prepareLoadGame("game");

        TestUtils.assertThrows(IllegalArgumentException.class, () -> otherServer.claimSeat(dave, "Alice"));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> otherServer.claimSeat(eve, "Carol"));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> otherServer.claimSeat(dave, "Nobody"));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> otherServer.claimSeat(host, "Carol"));
        otherServer.claimSeat(dave, "Carol");
        TestUtils.assertThrows(IllegalArgumentException.class, () -> otherServer.claimSeat(bob, "Carol"));
        otherServer.loadGame("game");

        assertEquals("The host holds the first seat.", OptionalInt.of(0), otherServer.seatOf(host));
        assertEquals("Bob takes the seat of his name.", OptionalInt.of(1), otherServer.seatOf(bob));
        assertEquals(OptionalInt.of(2), otherServer.seatOf(dave));
        assertEquals(OptionalInt.empty(), otherServer.seatOf(eve));
    }

    /**
     * Tests that a claim needs a prepared saved game.
     */
    public void testClaimNeedsAPreparedGame() {
        int user = server.logOn(new LogOnRequest("Name", "password")).userId();

        TestUtils.assertThrows(IllegalStateException.class, () -> server.claimSeat(user, "Name"));
    }

    /**
     * Tests that only the host may start a game through the protocol and that a seatless user
     * stays connected and is told so.
     * @throws Exception if the connection test fails.
     */
    public void testOnlyTheHostStartsGamesAndSeatlessUsersStayConnected() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Connection[] clients = new Connection[3];
            ConnectionToClient[] serverSides = new ConnectionToClient[3];
            String[] names = {"Guest", "Host", "Late"};
            try {
                for (int i = 0; i < 2; i++) {
                    connect(executor, listener, clients, serverSides, i, names[i]);
                }
                String scenario = new ClasspathScenarioSource().names().getFirst();
                clients[0].sendObject(new NewGameCommandToServer(scenario));
                ShowMessageCommandToClient refused = awaitMessage(clients[0], ShowMessageCommandToClient.class);
                assertTrue(refused.message(), refused.message().contains("Only the host"));
                assertNull(server.getWorld());

                clients[1].sendObject(new NewGameCommandToServer(scenario));
                assertEquals(0, awaitSeat(clients[1]));
                assertEquals(1, awaitSeat(clients[0]));

                connect(executor, listener, clients, serverSides, 2, names[2]);
                NoSeatCommandToClient noSeat = awaitMessage(clients[2], NoSeatCommandToClient.class);
                assertEquals(GameServer.NO_SEAT, noSeat.message());
                assertTrue(serverSides[2].isOpen());
                assertEquals(List.of("Guest", "Host", "Late"), server.getConnectedPlayerNames());
            } finally {
                for (int i = 0; i < 3; i++) {
                    if (clients[i] != null) clients[i].close();
                    if (serverSides[i] != null) serverSides[i].close();
                }
                executor.shutdownNow();
            }
        }
    }

    /**
     * Connects a client and logs it on.
     *
     * @param executor accepts the connection
     * @param listener the server socket
     * @param clients the client ends
     * @param serverSides the server ends
     * @param i the index of the client
     * @param name the username
     * @throws Exception if the connection fails
     */
    private void connect(ExecutorService executor, ServerSocket listener, Connection[] clients,
                         ConnectionToClient[] serverSides, int i, String name) throws Exception {
        Future<ConnectionToClient> serverSide = executor.submit(() -> ConnectionToClient.accept(listener.accept()));
        clients[i] = Connection.make(new InetSocketAddress(
                InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
        serverSides[i] = serverSide.get(2, TimeUnit.SECONDS);
        clients[i].sendObject(new LogOnRequest(name, "password", "Host".equals(name) ? HOST_TOKEN : null));
        server.addConnection(serverSides[i]);
    }

    /**
     * Updates the server until the client receives a new world and returns its seat.
     *
     * @param client the client connection
     * @return the player id of the client's seat
     * @throws InterruptedException if interrupted while waiting
     */
    private int awaitSeat(Connection client) throws InterruptedException {
        return awaitMessage(client, SetWorldCommandToClient.class).playerId();
    }

    /**
     * Tests that a client that connects but does not log on does not hold up the server, and that
     * its log-on fails when it disconnects.
     * @throws Exception if the connection test fails.
     */
    public void testSilentClientDoesNotBlockTheServer() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newFixedThreadPool(2);
            Future<ConnectionToClient> accepted = executor.submit(() -> ConnectionToClient.accept(listener.accept()));
            Connection silentClient = Connection.make(new InetSocketAddress(
                    InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
            ConnectionToClient serverSide = accepted.get(2, TimeUnit.SECONDS);
            try {
                Future<?> logOn = executor.submit(() -> server.addConnection(serverSide));

                // The server keeps running while it waits for the log-on.
                Future<?> update = executor.submit(server::update);
                update.get(2, TimeUnit.SECONDS);
                assertFalse("The log-on is still waiting.", logOn.isDone());

                silentClient.close();
                logOn.get(5, TimeUnit.SECONDS);
                assertFalse(serverSide.isOpen());
                assertEquals(0, server.getConnectedPlayerNames().size());
            } finally {
                silentClient.close();
                serverSide.close();
                executor.shutdownNow();
            }
        }
    }

    /**
     * Tests that a client that sends something else than a log-on request first is disconnected,
     * and that other clients can still log on.
     * @throws Exception if the connection test fails.
     */
    public void testWrongFirstMessageOnlyClosesThatConnection() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Connection[] clients = new Connection[2];
            ConnectionToClient[] serverSides = new ConnectionToClient[2];
            try {
                for (int i = 0; i < 2; i++) {
                    Future<ConnectionToClient> serverSide = executor.submit(() -> ConnectionToClient.accept(listener.accept()));
                    clients[i] = Connection.make(new InetSocketAddress(
                            InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
                    serverSides[i] = serverSide.get(2, TimeUnit.SECONDS);
                }

                clients[0].sendObject(new RefreshGameListsCommandToServer());
                server.addConnection(serverSides[0]);
                assertFalse(serverSides[0].isOpen());

                clients[1].sendObject(new LogOnRequest("Name", "password"));
                server.addConnection(serverSides[1]);
                assertTrue(((LogOnResponse) clients[1].receiveObject()).success());
                assertEquals(List.of("Name"), server.getConnectedPlayerNames());
            } finally {
                for (int i = 0; i < 2; i++) {
                    if (clients[i] != null) clients[i].close();
                    if (serverSides[i] != null) serverSides[i].close();
                }
                executor.shutdownNow();
            }
        }
    }

    /**
     * Tests that a disconnected client is removed and not processed repeatedly.
     * @throws Exception if the connection test fails.
     */
    public void testDisconnectedClientIsRemovedAfterUpdate() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<ConnectionToClient> serverConnectionFuture = executor.submit(() ->
                    ConnectionToClient.accept(listener.accept()));
            Connection clientConnection = Connection.make(new InetSocketAddress(
                    InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
            ConnectionToClient serverConnection = serverConnectionFuture.get(2, TimeUnit.SECONDS);
            AtomicInteger connectionChangeEvents = new AtomicInteger();
            server.addConnectedPlayersListener(names -> connectionChangeEvents.incrementAndGet());

            try {
                clientConnection.sendObject(new LogOnRequest("Name", "password"));
                server.addConnection(serverConnection);
                connectionChangeEvents.set(0);

                clientConnection.close();
                long deadline = System.currentTimeMillis() + 2_000;
                while (serverConnection.isOpen() && System.currentTimeMillis() < deadline) {
                    Thread.sleep(10);
                }
                assertFalse("Server connection should close after the client disconnects.",
                        serverConnection.isOpen());

                server.update();
                server.update();

                assertEquals("Disconnected clients should only be removed once.",
                        1, connectionChangeEvents.get());
            } finally {
                clientConnection.close();
                serverConnection.close();
                executor.shutdownNow();
            }
        }
    }

    /**
     * Tests that a server has one host at a time and that the host role is free again once the
     * host's user is disconnected.
     */
    public void testHostRoleIsFreeAfterTheHostIsDisconnected() {
        int host = server.logOn(new LogOnRequest("Host", "host", HOST_TOKEN)).userId();
        Lobby.LogOnResult second = server.logOn(new LogOnRequest("Other", "other", HOST_TOKEN));
        assertFalse(second.success());
        assertEquals("A host is already logged on.", second.refusal());

        server.disconnectUser(host);

        Lobby.LogOnResult again = server.logOn(new LogOnRequest("Other", "other", HOST_TOKEN));
        assertTrue(again.refusal(), again.success());
        assertEquals(List.of("Other"), server.getConnectedPlayerNames());
        server.newGame(new ClasspathScenarioSource().names().getFirst());
        assertEquals(OptionalInt.of(0), server.seatOf(again.userId()));
    }

    /**
     * Tests that a host whose connection drops is removed by the server, so the host role is free
     * again without any call that no message reaches.
     * @throws Exception if the connection test fails.
     */
    public void testHostRoleIsFreeAfterTheHostConnectionDrops() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Connection[] clients = new Connection[1];
            ConnectionToClient[] serverSides = new ConnectionToClient[1];
            try {
                connect(executor, listener, clients, serverSides, 0, "Host");
                assertEquals(List.of("Host"), server.getConnectedPlayerNames());
                assertFalse(server.logOn(new LogOnRequest("Other", "other", HOST_TOKEN)).success());

                clients[0].close();
                long deadline = System.currentTimeMillis() + 2_000;
                while (serverSides[0].isOpen() && System.currentTimeMillis() < deadline) {
                    Thread.sleep(10);
                }
                server.update();

                assertEquals(List.of(), server.getConnectedPlayerNames());
                assertTrue("The host role is free again.",
                        server.logOn(new LogOnRequest("Other", "other", HOST_TOKEN)).success());
            } finally {
                if (clients[0] != null) clients[0].close();
                if (serverSides[0] != null) serverSides[0].close();
                executor.shutdownNow();
            }
        }
    }

    /**
     * Tests that the server applies a client's move as the player of the sending
     * connection, whatever player the move claims, and rejects moves a client may
     * not send.
     * @throws Exception if the connection test fails.
     */
    public void testClientMovesActForTheSendingPlayer() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Connection[] clients = new Connection[2];
            ConnectionToClient[] serverSides = new ConnectionToClient[2];
            try {
                for (int i = 0; i < 2; i++) {
                    Future<ConnectionToClient> serverSide = executor.submit(() -> ConnectionToClient.accept(listener.accept()));
                    clients[i] = Connection.make(new InetSocketAddress(
                            InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
                    serverSides[i] = serverSide.get(2, TimeUnit.SECONDS);
                    clients[i].sendObject(new LogOnRequest("Name" + i, "password" + i));
                    server.addConnection(serverSides[i]);
                }
                server.newGame(new ClasspathScenarioSource().names().getFirst());
                UnmodifiableWorld world = server.getWorld();
                Player sender = world.getPlayer(world.getPlayerIndex(0));
                Player other = world.getPlayer(world.getPlayerIndex(1));
                Money senderBalance = world.getCurrentBalance(sender);
                Money otherBalance = world.getCurrentBalance(other);

                // Player 0 claims to be player 1 when issuing a bond.
                clients[0].sendObject(new MoveGeneratorToServer(new IssueBondMoveGenerator(other)));
                assertTrue(awaitStatus(clients[0]).isSuccess());

                assertEquals(Money.add(senderBalance, EconomyConstants.BOND_VALUE_ISSUE), world.getCurrentBalance(sender));
                assertEquals(otherBalance, world.getCurrentBalance(other));

                // Moves only the server may make are rejected, including hand-made transactions.
                int playerCount = world.getPlayers().size();
                clients[0].sendObject(new MoveToServer(new AddPlayerMove(new Player(playerCount, "Intruder"))));
                assertFalse(awaitStatus(clients[0]).isSuccess());
                assertEquals(playerCount, world.getPlayers().size());
                Transaction gift = new Transaction(
                        TransactionCategory.MISC_INCOME, new Money(1000), world.getClock().getCurrentTime());
                clients[0].sendObject(new MoveToServer(new AddTransactionMove(sender, gift)));
                assertFalse(awaitStatus(clients[0]).isSuccess());
                assertEquals(Money.add(senderBalance, EconomyConstants.BOND_VALUE_ISSUE), world.getCurrentBalance(sender));

                // A generator that fails on the server is refused instead of ending the server update.
                clients[0].sendObject(new MoveGeneratorToServer(new BuildStationMoveGenerator(new IntPoint2D(0, 0), 0, sender)));
                assertFalse(awaitStatus(clients[0]).isSuccess());

                // Only the host may change the game speed.
                Speed speed = world.getSpeed();
                Speed otherSpeed = speed == Speed.FAST ? Speed.SLOW : Speed.FAST;
                clients[1].sendObject(new MoveToServer(new ChangeGameSpeedMove(sender, otherSpeed)));
                assertFalse(awaitStatus(clients[1]).isSuccess());
                assertEquals(speed, world.getSpeed());
                clients[0].sendObject(new MoveToServer(new ChangeGameSpeedMove(sender, otherSpeed)));
                assertTrue(awaitStatus(clients[0]).isSuccess());
                assertEquals(otherSpeed, world.getSpeed());

                // A move that is not wrapped in a message is not part of the protocol: the server
                // neither applies nor answers it, so the next reply is the one to the generator.
                clients[0].sendObject(new ChangeGameSpeedMove(sender, speed));
                clients[0].sendObject(new MoveGeneratorToServer(new IssueBondMoveGenerator(sender)));
                assertTrue(awaitMessage(clients[0], MoveReplyToClient.class).forGenerator());
                assertEquals(otherSpeed, world.getSpeed());
            } finally {
                for (int i = 0; i < 2; i++) {
                    if (clients[i] != null) clients[i].close();
                    if (serverSides[i] != null) serverSides[i].close();
                }
                executor.shutdownNow();
            }
        }
    }

    /**
     * Tests that the server answers a world request with its world, to the requesting client only.
     * @throws Exception if the connection test fails.
     */
    public void testWorldRequestIsAnsweredToTheRequestingClientOnly() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Connection[] clients = new Connection[2];
            ConnectionToClient[] serverSides = new ConnectionToClient[2];
            try {
                for (int i = 0; i < 2; i++) {
                    Future<ConnectionToClient> serverSide = executor.submit(() -> ConnectionToClient.accept(listener.accept()));
                    clients[i] = Connection.make(new InetSocketAddress(
                            InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
                    serverSides[i] = serverSide.get(2, TimeUnit.SECONDS);
                    clients[i].sendObject(new LogOnRequest("Name" + i, "password" + i));
                    server.addConnection(serverSides[i]);
                }
                server.newGame(new ClasspathScenarioSource().names().getFirst());
                awaitWorld(clients[0], SetWorldCommandToClient.class);
                awaitWorld(clients[1], SetWorldCommandToClient.class);

                clients[0].sendObject(new RequestWorldCommandToServer());

                assertEquals(server.getWorld(), awaitWorld(clients[0], ResyncWorldCommandToClient.class));
                long until = System.currentTimeMillis() + 200;
                while (System.currentTimeMillis() < until) {
                    server.update();
                    for (Serializable message : clients[1].getReceivedObjects()) {
                        assertFalse("Only the requesting client gets the world.",
                                message instanceof ResyncWorldCommandToClient || message instanceof SetWorldCommandToClient);
                    }
                    Thread.sleep(10);
                }
            } finally {
                for (int i = 0; i < 2; i++) {
                    if (clients[i] != null) clients[i].close();
                    if (serverSides[i] != null) serverSides[i].close();
                }
                executor.shutdownNow();
            }
        }
    }

    /**
     * Tests that a failed command is shown to the client that sent it and that the server goes on
     * to handle the next command.
     * @throws Exception if the connection test fails.
     */
    public void testFailedCommandIsShownToItsSender() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Connection client = null;
            ConnectionToClient serverSide = null;
            try {
                Future<ConnectionToClient> accepted = executor.submit(() -> ConnectionToClient.accept(listener.accept()));
                client = Connection.make(new InetSocketAddress(
                        InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
                serverSide = accepted.get(2, TimeUnit.SECONDS);
                client.sendObject(new LogOnRequest("Host", "password", HOST_TOKEN));
                server.addConnection(serverSide);

                client.sendObject(new NewGameCommandToServer("No such scenario"));
                ShowMessageCommandToClient shown = awaitMessage(client, ShowMessageCommandToClient.class);
                assertTrue(shown.message(), shown.message().startsWith("Could not start the scenario No such scenario"));

                client.sendObject(new RefreshGameListsCommandToServer());
                assertNotNull(awaitMessage(client, SetGameListsCommandToClient.class));
            } finally {
                if (client != null) client.close();
                if (serverSide != null) serverSide.close();
                executor.shutdownNow();
            }
        }
    }

    /**
     * Updates the server until the client receives a message of the given type.
     *
     * @param client the client connection
     * @param type the type of message to wait for
     * @param <T> the type of message
     * @return the received message
     * @throws InterruptedException if interrupted while waiting
     */
    private <T> T awaitMessage(Connection client, Class<T> type) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5_000;
        while (System.currentTimeMillis() < deadline) {
            server.update();
            for (Serializable message : client.getReceivedObjects()) {
                if (type.isInstance(message)) {
                    return type.cast(message);
                }
            }
            Thread.sleep(10);
        }
        throw new AssertionError("No " + type.getSimpleName() + " received.");
    }

    /**
     * Updates the server until the client receives a world in a command of the given type.
     *
     * @param client the client connection
     * @param commandType the type of command that carries the world
     * @return the received world
     * @throws InterruptedException if interrupted while waiting
     */
    private World awaitWorld(Connection client, Class<? extends CommandToClient> commandType)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5_000;
        while (System.currentTimeMillis() < deadline) {
            server.update();
            for (Serializable message : client.getReceivedObjects()) {
                if (commandType.isInstance(message)) {
                    return switch (message) {
                        case SetWorldCommandToClient(World world, int playerId) -> world;
                        case ResyncWorldCommandToClient(World world, int playerId) -> world;
                        default -> throw new AssertionError(commandType.getSimpleName() + " carries no world.");
                    };
                }
            }
            Thread.sleep(10);
        }
        throw new AssertionError("No world received.");
    }

    /**
     * Updates the server until the client receives a move status.
     *
     * @param client the client connection
     * @return the received status
     * @throws InterruptedException if interrupted while waiting
     */
    private MoveStatus awaitStatus(Connection client) throws InterruptedException {
        return awaitMessage(client, MoveReplyToClient.class).status();
    }

    /**
     * Ensures server updates cannot send game moves before a new game's world is installed.
     *
     * @throws Exception if the concurrency test fails.
     */
    public void testNewGameBlocksServerUpdatesUntilWorldIsInstalled() throws Exception {
        CountDownLatch scenarioLoadStarted = new CountDownLatch(1);
        CountDownLatch allowScenarioLoad = new CountDownLatch(1);
        CountDownLatch updateAttempted = new CountDownLatch(1);
        ClasspathScenarioSource scenarioSource = new ClasspathScenarioSource();
        ScenarioSource blockingScenarioSource = new ScenarioSource() {
            /** Returns the scenarios available from the classpath source. */
            @Override
            public List<String> names() {
                return scenarioSource.names();
            }

            /** Waits until the test permits scenario loading to complete. */
            @Override
            public ScenarioData load(String name) throws IOException {
                scenarioLoadStarted.countDown();
                try {
                    if (!allowScenarioLoad.await(2, TimeUnit.SECONDS)) {
                        throw new IOException("Timed out waiting to release scenario loading.");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Interrupted while waiting to load the scenario.", e);
                }
                return scenarioSource.load(name);
            }
        };
        TrackingSimulation concurrentSimulation = new TrackingSimulation();
        GameServer concurrentServer =
                new GameServer(blockingScenarioSource, new InMemorySavedGameStore(), concurrentSimulation);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> newGame = executor.submit(() -> concurrentServer.newGame(
                    scenarioSource.names().getFirst()));
            assertTrue("New-game setup should start loading the scenario.",
                    scenarioLoadStarted.await(2, TimeUnit.SECONDS));

            Future<?> update = executor.submit(() -> {
                updateAttempted.countDown();
                concurrentServer.update();
            });
            assertTrue("The server update should attempt to run.",
                    updateAttempted.await(2, TimeUnit.SECONDS));
            assertEquals("Server updates must wait for the initial world broadcast.",
                    0, concurrentSimulation.updateCount.get());

            allowScenarioLoad.countDown();
            newGame.get(5, TimeUnit.SECONDS);
            update.get(5, TimeUnit.SECONDS);

            assertNotNull("New-game setup should install its world.", concurrentServer.getWorld());
            assertEquals("The waiting server update should run after game setup.", 1,
                    concurrentSimulation.updateCount.get());
        } finally {
            allowScenarioLoad.countDown();
            executor.shutdownNow();
        }
    }

    /** Counts its updates and makes no moves, so tests control the world themselves. */
    private static final class TrackingSimulation implements GameSimulation {

        private final AtomicInteger updateCount = new AtomicInteger();
        private final AtomicInteger restartCount = new AtomicInteger();

        /** Records a simulation update. */
        @Override
        public void update(UnmodifiableWorld world, MoveReceiver moveReceiver, PlayerMessageReceiver messageReceiver) {
            updateCount.incrementAndGet();
        }

        /** Records a restart. */
        @Override
        public void restart() {
            restartCount.incrementAndGet();
        }
    }
}