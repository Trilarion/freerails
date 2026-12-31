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
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.automation.MonthEndMoves;
import freerails.move.automation.YearEndMoves;
import freerails.move.game.AddPlayerMove;
import freerails.move.game.AdvanceClockMove;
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
import freerails.network.message.ShutdownCommandToServer;
import freerails.model.simulation.Speed;
import freerails.util.geometry.IntPoint2D;
import freerails.server.storage.GameData;
import freerails.server.simulation.GameSimulation;
import freerails.server.simulation.PlayerMessageReceiver;
import freerails.util.net.Connection;
import freerails.model.economy.EconomyConstants;
import freerails.network.ConnectionToClient;
import freerails.network.LogOnRequest;
import freerails.network.LogOnResponse;
import freerails.util.TestUtils;
import freerails.network.NetworkLimits;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Serializable;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import freerails.server.storage.PlayerAccount;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests the {@link GameServer}.
 */
public class GameServerTest {

    private static final String HOST_TOKEN = "host-token";

    private GameServer server;
    private InMemoryGameStore gameStore;
    private TrackingSimulation simulation;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {
        gameStore = new InMemoryGameStore();
        simulation = new TrackingSimulation();
        server = new GameServer(gameStore, simulation, HOST_TOKEN);
    }

    /**
     * Tests that logging on enters the lobby without a player, that joining is a second step, that
     * a new game seats the users who joined in the order they joined, and that a user who logs on
     * during a game stays without a seat. The seat rules themselves are tested in {@link LobbyTest}.
     */
    @Test
    public void testJoiningIsASecondStepAfterLoggingOn() {
        int guest = server.logOn(new LogOnRequest("Guest")).userId();
        int host = server.logOn(new LogOnRequest("Host", null, HOST_TOKEN)).userId();
        int bystander = server.logOn(new LogOnRequest("Bystander")).userId();

        server.joinGame(host, null);
        server.joinGame(guest, null);
        server.newGame(new ClasspathScenarioSource().names().getFirst());
        assertEquals(List.of("Host", "Guest"), server.getPlayerNames());
        assertEquals(OptionalInt.of(0), server.seatOf(host));
        assertEquals(OptionalInt.of(1), server.seatOf(guest));
        assertEquals(OptionalInt.empty(), server.seatOf(bystander), "Logging on alone gives no seat.");

        int late = server.logOn(new LogOnRequest("Late")).userId();
        assertEquals(List.of("Guest", "Host", "Bystander", "Late"), server.getConnectedPlayerNames());
        assertEquals(OptionalInt.empty(), server.seatOf(late), "A late user has no seat.");
        TestUtils.assertThrows(IllegalArgumentException.class, () -> server.joinGame(late, null));
    }

    /**
     * Tests that a seat stays reserved for its user when the user is disconnected, that the user
     * takes it again by logging on with their token, and that nobody else can take it until the
     * host releases it.
     */
    @Test
    public void testSeatStaysReservedUntilTheHostReleasesIt() {
        Lobby.LogOnResult guest = server.logOn(new LogOnRequest("Guest"));
        server.joinGame(guest.userId(), null);
        server.newGame(new ClasspathScenarioSource().names().getFirst(), 0);
        int late = server.logOn(new LogOnRequest("Late")).userId();

        server.disconnectUser(guest.userId());
        assertEquals(List.of("Guest"), server.getPlayerNames(), "The player stays in the game.");
        TestUtils.assertThrows(IllegalArgumentException.class, () -> server.joinGame(late, "Guest"));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> server.joinGame(late, null));

        int back = server.logOn(new LogOnRequest("Guest", guest.token())).userId();
        assertEquals(OptionalInt.of(0), server.seatOf(back), "The user logs on again with their token.");
        assertEquals(List.of("Late", "Guest"), server.getConnectedPlayerNames());

        server.disconnectUser(back);
        server.releaseSeat("Guest", false);
        server.joinGame(late, "Guest");
        assertEquals(OptionalInt.of(0), server.seatOf(late));
        Lobby.LogOnResult again = server.logOn(new LogOnRequest("Guest", guest.token()));
        assertTrue(again.success(), again.refusal());
        assertEquals(OptionalInt.empty(), server.seatOf(again.userId()),
                "The token of the first user owns nothing anymore.");
    }

    /** Tests that a user who leaves opens the seat at once. */
    @Test
    public void testLeavingOpensTheSeat() {
        int guest = server.logOn(new LogOnRequest("Guest")).userId();
        int late = server.logOn(new LogOnRequest("Late")).userId();
        server.joinGame(guest, null);
        server.newGame(new ClasspathScenarioSource().names().getFirst());

        server.leaveGame(guest);
        assertEquals(OptionalInt.empty(), server.seatOf(guest));
        server.joinGame(late, null);
        assertEquals(OptionalInt.of(0), server.seatOf(late), "The seat was open at once.");
        assertEquals(List.of("Guest"), server.getPlayerNames(), "The player keeps their name.");
    }

    /** Tests that a kick bars the user from the seat, while a release does not. */
    @Test
    public void testKickBarsTheUserFromTheSeat() {
        int first = server.logOn(new LogOnRequest("First")).userId();
        int second = server.logOn(new LogOnRequest("Second")).userId();
        server.joinGame(first, null);
        server.newGame(new ClasspathScenarioSource().names().getFirst(), 1);

        server.releaseSeat("First", true);
        assertEquals(OptionalInt.empty(), server.seatOf(first));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> server.joinGame(first, "First"));
        server.joinGame(second, "First");
        assertEquals(OptionalInt.of(0), server.seatOf(second));

        server.releaseSeat("First", false);
        TestUtils.assertThrows(IllegalArgumentException.class, () -> server.joinGame(first, "First"));
        server.joinGame(first, "Open seat 1");
        assertEquals(OptionalInt.of(1), server.seatOf(first), "The kicked user takes another seat.");
        TestUtils.assertThrows(IllegalArgumentException.class, () -> server.releaseSeat("Nobody", false));
    }

    /** Tests that the host starts a game with open seats that latecomers take in the middle of it. */
    @Test
    public void testLatecomersTakeTheExtraSeats() {
        int host = server.logOn(new LogOnRequest("Host", null, HOST_TOKEN)).userId();
        server.joinGame(host, null);
        server.newGame(new ClasspathScenarioSource().names().getFirst(), 2);
        assertEquals(List.of("Host", "Open seat 1", "Open seat 2"), server.getPlayerNames());
        assertEquals(3, server.getWorld().getPlayers().size());

        int late = server.logOn(new LogOnRequest("Late")).userId();
        server.joinGame(late, "Open seat 2");
        assertEquals(OptionalInt.of(2), server.seatOf(late));
        int later = server.logOn(new LogOnRequest("Later")).userId();
        server.joinGame(later, null);
        assertEquals(OptionalInt.of(1), server.seatOf(later), "The first open seat.");
        int tooLate = server.logOn(new LogOnRequest("TooLate")).userId();
        TestUtils.assertThrows(IllegalArgumentException.class, () -> server.joinGame(tooLate, null));
    }

    /**
     * Tests that a new game has computer-controlled railroads with the same start as the others,
     * and that they stay the computer's in a loaded game and in a new game from the saved position.
     * @throws Exception if the game cannot be saved or loaded.
     */
    @Test
    public void testComputerRailroads() throws Exception {
        int host = server.logOn(new LogOnRequest("Host", null, HOST_TOKEN)).userId();
        server.joinGame(host, null);
        server.newGame(new ClasspathScenarioSource().names().getFirst(), 1, 2);
        List<String> names = server.getPlayerNames();
        assertEquals(4, names.size());
        assertEquals(List.of("Host", "Open seat 1"), names.subList(0, 2));
        UnmodifiableWorld world = server.getWorld();
        assertEquals(world.getCurrentBalance(world.getPlayer(0)), world.getCurrentBalance(world.getPlayer(3)));
        List<String> railroads = world.getPlayers().stream().map(world::getRailroadName).toList();
        assertEquals(4, Set.copyOf(railroads).size(), "Every railroad has its own name.");
        assertTrue(world.getRailroadNames().containsAll(railroads));

        server.saveGame("game");
        assertEquals(List.of(false, false, true, true),
                gameStore.load("game").accounts().stream().map(PlayerAccount::computer).toList());
        server.loadGame("game");
        TestUtils.assertThrows(IllegalArgumentException.class, () -> server.joinGame(host, names.get(2)));

        server.newGame("game", 0, 1);
        assertEquals(names, server.getPlayerNames().subList(0, 4),
                "The computer keeps its players and gets one more.");
        assertEquals(5, server.getPlayerNames().size());
        UnmodifiableWorld next = server.getWorld();
        assertEquals(railroads, next.getPlayers().stream().map(next::getRailroadName).limit(4).toList());
        server.saveGame("game2");
        assertEquals(List.of(false, false, true, true, true),
                gameStore.load("game2").accounts().stream().map(PlayerAccount::computer).toList());
    }

    /** Tests that a rename changes the user's name and the name of the player in the world. */
    @Test
    public void testRenameChangesThePlayerToo() {
        int guest = server.logOn(new LogOnRequest("Guest")).userId();
        int other = server.logOn(new LogOnRequest("Other")).userId();
        server.joinGame(guest, null);
        server.newGame(new ClasspathScenarioSource().names().getFirst());

        server.rename(guest, "Guestlet");
        assertEquals(List.of("Guestlet"), server.getPlayerNames());
        assertEquals("Guestlet", server.getWorld().getPlayer(0).getName());
        assertEquals(OptionalInt.of(0), server.seatOf(guest));
        assertEquals(List.of("Guestlet", "Other"), server.getConnectedPlayerNames());

        TestUtils.assertThrows(IllegalArgumentException.class, () -> server.rename(other, "guestLET"));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> server.rename(other, "  "));
        server.rename(other, "Somebody");
        assertEquals(List.of("Guestlet"), server.getPlayerNames(), "A user without a seat changes only their name.");
    }

    /**
     * Tests that the simulation runs only while a game is in progress and restarts its timing with
     * each new or loaded game.
     * @throws Exception if saving or loading the game fails.
     */
    @Test
    public void testSimulationRunsOnlyDuringAGame() throws Exception {
        assertTrue(server.logOn(new LogOnRequest("Name")).success());
        server.update();
        assertEquals(0, simulation.updateCount.get(), "No game, no simulation.");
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
     * Tests that a new game and a loaded game start paused, also a game saved while it ran.
     * @throws Exception if saving or loading the game fails.
     */
    @Test
    public void testGamesStartPaused() throws Exception {
        server.newGame(new ClasspathScenarioSource().names().getFirst());
        assertEquals(Speed.PAUSE, server.getWorld().getSpeed());

        server.saveGame("game");
        GameData saved = gameStore.load("game");
        saved.world().setSpeed(Speed.FAST);
        gameStore.save("game", saved);
        server.loadGame("game");
        assertEquals(Speed.PAUSE, server.getWorld().getSpeed());
    }

    /**
     * Tests that saving without a game in progress fails instead of saving nothing.
     */
    @Test
    public void testSaveGameNeedsAGame() {
        try {
            server.saveGame("game");
            fail("There is no game to save.");
        } catch (IllegalStateException | IOException expected) {
            assertTrue(gameStore.savedNames().isEmpty());
        }
    }

    /**
     * Tests that a new game has a player, with starting money, for each logged-on user.
     */
    @Test
    public void testNewGameHasAPlayerPerUser() {
        int name = server.logOn(new LogOnRequest("Name")).userId();
        int name2 = server.logOn(new LogOnRequest("Name2")).userId();
        server.joinGame(name, null);
        server.joinGame(name2, null);
        server.newGame(new ClasspathScenarioSource().names().getFirst());

        UnmodifiableWorld world = server.getWorld();
        assertEquals(2, world.getPlayers().size());
        assertEquals("Name", world.getPlayer(0).getName());
        assertEquals("Name2", world.getPlayer(1).getName());
        assertTrue(world.getCurrentBalance(world.getPlayer(1)).amount() > 0);
    }

    /**
     * Tests that a loaded game gives each seat back to the user whose token the saved game
     * remembers, when that user logs on, and keeps the others logged on without a seat.
     * @throws Exception if loading the game fails.
     */
    @Test
    public void testLoadGameSeatsUsersByToken() throws Exception {
        Lobby.LogOnResult first = server.logOn(new LogOnRequest("Name"));
        Lobby.LogOnResult second = server.logOn(new LogOnRequest("Name2"));
        server.joinGame(first.userId(), null);
        server.joinGame(second.userId(), null);
        server.newGame(new ClasspathScenarioSource().names().getFirst());
        server.saveGame("game");

        GameServer otherServer = new GameServer(gameStore, new TrackingSimulation());
        int other = otherServer.logOn(new LogOnRequest("Other")).userId();
        otherServer.loadGame("game");

        assertEquals(2, otherServer.getWorld().getPlayers().size());
        assertEquals(List.of("Name", "Name2"), otherServer.getPlayerNames());
        assertEquals(OptionalInt.empty(), otherServer.seatOf(other), "Other stays logged on without a seat.");
        int stranger = otherServer.logOn(new LogOnRequest("Stranger", "not-a-token")).userId();
        assertEquals(OptionalInt.empty(), otherServer.seatOf(stranger), "A token that owns no seat gives none.");
        int name2 = otherServer.logOn(new LogOnRequest("Name2", second.token())).userId();
        assertEquals(OptionalInt.of(1), otherServer.seatOf(name2));
        int name = otherServer.logOn(new LogOnRequest("Name", first.token())).userId();
        assertEquals(OptionalInt.of(0), otherServer.seatOf(name));
    }

    /**
     * Tests that a saved game from before tokens, which kept a password, loads with open seats.
     * @throws Exception if loading the game fails.
     */
    @Test
    public void testGameWithOpenSeatsLoads() throws Exception {
        int host = server.logOn(new LogOnRequest("Host", null, HOST_TOKEN)).userId();
        server.joinGame(host, null);
        server.newGame(new ClasspathScenarioSource().names().getFirst(), 1);
        server.releaseSeat("Host", false);
        server.saveGame("game");

        GameServer otherServer = new GameServer(gameStore, new TrackingSimulation());
        int guest = otherServer.logOn(new LogOnRequest("Guest")).userId();
        otherServer.loadGame("game");
        assertEquals(List.of("Host", "Open seat 1"), otherServer.getPlayerNames());
        otherServer.joinGame(guest, "Open seat 1");
        assertEquals(OptionalInt.of(1), otherServer.seatOf(guest));
    }

    /**
     * Tests that the host prepares a saved game, that its former owners hold their seats when they
     * log on with their token, that other users take open seats, that the host frees a seat that
     * is reserved, and that loading it gives each seat to the user who holds it.
     * @throws Exception if loading the game fails.
     */
    @Test
    public void testPreparedGameSeatsTheUsersWhoTookThem() throws Exception {
        Lobby.LogOnResult alice = server.logOn(new LogOnRequest("Alice"));
        Lobby.LogOnResult bob = server.logOn(new LogOnRequest("Bob"));
        Lobby.LogOnResult carol = server.logOn(new LogOnRequest("Carol"));
        server.joinGame(alice.userId(), null);
        server.joinGame(bob.userId(), null);
        server.joinGame(carol.userId(), null);
        server.newGame(new ClasspathScenarioSource().names().getFirst());
        server.saveGame("game");

        GameServer otherServer = new GameServer(gameStore, new TrackingSimulation(), HOST_TOKEN);
        int host = otherServer.logOn(new LogOnRequest("Host", null, HOST_TOKEN)).userId();
        int dave = otherServer.logOn(new LogOnRequest("Dave")).userId();
        otherServer.prepareLoadGame("game");
        int bobAgain = otherServer.logOn(new LogOnRequest("Bob", bob.token())).userId();

        TestUtils.assertThrows(IllegalArgumentException.class, () -> otherServer.joinGame(dave, "Alice"));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> otherServer.joinGame(dave, "Nobody"));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> otherServer.joinGame(bobAgain, "Carol"));
        otherServer.releaseSeat("Carol", false);
        otherServer.joinGame(dave, "Carol");
        otherServer.releaseSeat("Alice", false);
        otherServer.joinGame(host, "Alice");
        TestUtils.assertThrows(IllegalArgumentException.class, () -> otherServer.joinGame(bobAgain, "Carol"));
        assertNull(otherServer.getWorld(), "Preparing does not start the game.");
        otherServer.loadGame("game");

        assertEquals(OptionalInt.of(0), otherServer.seatOf(host));
        assertEquals(OptionalInt.of(1), otherServer.seatOf(bobAgain), "Bob holds his own seat.");
        assertEquals(OptionalInt.of(2), otherServer.seatOf(dave));
    }

    /**
     * Tests that a user who logs on to a restarted server before the host chooses the saved game
     * gets their seat back when the host does.
     * @throws Exception if loading the game fails.
     */
    @Test
    public void testSeatComesBackAfterARestartBeforeTheGameIsChosen() throws Exception {
        Lobby.LogOnResult alice = server.logOn(new LogOnRequest("Alice", null, HOST_TOKEN));
        server.joinGame(alice.userId(), null);
        server.newGame(new ClasspathScenarioSource().names().getFirst(), 0);
        server.saveGame("game");

        GameServer restarted = new GameServer(gameStore, new TrackingSimulation(),
                HOST_TOKEN);
        Lobby.LogOnResult again = restarted.logOn(new LogOnRequest("Alice", alice.token(), HOST_TOKEN));
        assertEquals(alice.token(), again.token());
        restarted.prepareLoadGame("game");
        restarted.loadGame("game");
        assertEquals(OptionalInt.of(0), restarted.seatOf(again.userId()));
    }

    /**
     * Tests that a new game can start from the position of a saved game: a user who took a seat of
     * the prepared game keeps it, the others take over the players of owners who are not there, and
     * a player is added for each user who finds no seat and for each extra seat.
     * @throws Exception if the game cannot be saved or loaded.
     */
    @Test
    public void testNewGameStartsFromASavedGame() throws Exception {
        Lobby.LogOnResult alice = server.logOn(new LogOnRequest("Alice"));
        Lobby.LogOnResult bob = server.logOn(new LogOnRequest("Bob"));
        server.joinGame(alice.userId(), null);
        server.joinGame(bob.userId(), null);
        server.newGame(new ClasspathScenarioSource().names().getFirst());
        server.saveGame("game");
        UnmodifiableWorld saved = gameStore.load("game").world();

        GameServer other = new GameServer(gameStore, new TrackingSimulation(), HOST_TOKEN);
        int host = other.logOn(new LogOnRequest("Host", null, HOST_TOKEN)).userId();
        int bobAgain = other.logOn(new LogOnRequest("Bob", bob.token())).userId();
        int carol = other.logOn(new LogOnRequest("Carol")).userId();
        other.joinGame(host, null);
        other.joinGame(carol, null);
        other.prepareLoadGame("game");
        other.newGame("game", 1);

        assertEquals(List.of("Alice", "Bob", "Carol", "Open seat 1"),
                other.getPlayerNames(), "The players keep their names.");
        assertEquals(OptionalInt.of(0), other.seatOf(host), "Alice is not there, so her seat is open.");
        assertEquals(OptionalInt.of(1), other.seatOf(bobAgain));
        assertEquals(OptionalInt.of(2), other.seatOf(carol));
        UnmodifiableWorld world = other.getWorld();
        for (int x = 0; x < saved.getMapSize().x(); x++) {
            for (int y = 0; y < saved.getMapSize().y(); y++) {
                IntPoint2D location = new IntPoint2D(x, y);
                assertEquals(saved.getTile(location), world.getTile(location), "The map is that of the saved game.");
            }
        }
        assertEquals(List.copyOf(saved.getTransactions(saved.getPlayer(0))),
                List.copyOf(world.getTransactions(world.getPlayer(0))));
        assertTrue(world.getCurrentBalance(world.getPlayer(3)).amount() > 0,
                "Added players have the starting money.");
    }

    /**
     * Tests that a new game from a saved game that was not prepared ignores who owned its seats, but
     * prefers the seat of the user's own name.
     * @throws Exception if the game cannot be saved or loaded.
     */
    @Test
    public void testNewGameFromAnUnpreparedSavedGame() throws Exception {
        int alice = server.logOn(new LogOnRequest("Alice")).userId();
        int bob = server.logOn(new LogOnRequest("Bob")).userId();
        server.joinGame(alice, null);
        server.joinGame(bob, null);
        server.newGame(new ClasspathScenarioSource().names().getFirst());
        server.saveGame("game");

        GameServer other = new GameServer(gameStore, new TrackingSimulation(), HOST_TOKEN);
        int newBob = other.logOn(new LogOnRequest("Bob")).userId();
        other.joinGame(newBob, null);
        other.newGame("game", 0);

        assertEquals(List.of("Alice", "Bob"), other.getPlayerNames());
        assertEquals(OptionalInt.of(1), other.seatOf(newBob));
        int late = other.logOn(new LogOnRequest("Late")).userId();
        other.joinGame(late, null);
        assertEquals(OptionalInt.of(0), other.seatOf(late), "Alice's seat is open.");
    }

    /** Tests that a scenario cannot be continued like a saved game. */
    @Test
    public void testScenarioIsNoSavedGame() {
        String scenario = new ClasspathScenarioSource().names().getFirst();
        TestUtils.assertThrows(IOException.class, () -> server.loadGame(scenario));
        TestUtils.assertThrows(IOException.class, () -> server.prepareLoadGame(scenario));
    }

    /** Tests that a game without players and open seats starts and runs through a year. */
    @Test
    public void testGameWithoutPlayersRuns() {
        GameServer empty = new GameServer(gameStore, new YearSimulation(),
                HOST_TOKEN);
        empty.logOn(new LogOnRequest("Host", null, HOST_TOKEN));
        empty.newGame(new ClasspathScenarioSource().names().getFirst(), 0);
        int startYear = empty.getWorld().getClock().getCurrentYear();

        empty.update();

        assertEquals(startYear + 1, empty.getWorld().getClock().getCurrentYear());
        assertEquals(List.of(), empty.getPlayerNames());
    }

    /**
     * Tests that joining a seat needs a game.
     */
    @Test
    public void testSeatNeedsAGame() {
        int user = server.logOn(new LogOnRequest("Name")).userId();

        TestUtils.assertThrows(IllegalArgumentException.class, () -> server.joinGame(user, "Name"));
    }

    /**
     * Tests that only the host may start a game through the protocol and that a seatless user
     * stays connected and is told so.
     * @throws Exception if the connection test fails.
     */
    @Test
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
                server.joinGame(1, null);
                server.joinGame(0, null);
                String scenario = new ClasspathScenarioSource().names().getFirst();
                clients[0].sendObject(new NewGameCommandToServer(scenario));
                ShowMessageCommandToClient refused = awaitMessage(clients[0], ShowMessageCommandToClient.class);
                assertTrue(refused.message().contains("Only the host"), refused.message());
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
     * Tests that only the host may shut the server down, and only if its owner allows it.
     * @throws Exception if the connection test fails.
     */
    @Test
    public void testOnlyTheHostShutsTheServerDown() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Connection[] clients = new Connection[2];
            ConnectionToClient[] serverSides = new ConnectionToClient[2];
            try {
                connect(executor, listener, clients, serverSides, 0, "Guest");
                connect(executor, listener, clients, serverSides, 1, "Host");
                AtomicInteger shutdowns = new AtomicInteger();

                clients[0].sendObject(new ShutdownCommandToServer());
                assertTrue(awaitMessage(clients[0], ShowMessageCommandToClient.class).message().contains("Only the host"));
                clients[1].sendObject(new ShutdownCommandToServer());
                assertTrue(awaitMessage(clients[1], ShowMessageCommandToClient.class).message().contains("cannot be shut down"));
                assertEquals(0, shutdowns.get());

                server.setShutdownHandler(shutdowns::incrementAndGet);
                clients[1].sendObject(new ShutdownCommandToServer());
                awaitMessage(clients[1], ShowMessageCommandToClient.class);
                assertEquals(1, shutdowns.get());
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
        clients[i].sendObject(new LogOnRequest(name, null, "Host".equals(name) ? HOST_TOKEN : null));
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
    @Test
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
                assertFalse(logOn.isDone(), "The log-on is still waiting.");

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
    @Test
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

                clients[1].sendObject(new LogOnRequest("Name"));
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
    @Test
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
                clientConnection.sendObject(new LogOnRequest("Name"));
                server.addConnection(serverConnection);
                connectionChangeEvents.set(0);

                clientConnection.close();
                long deadline = System.currentTimeMillis() + 2_000;
                while (serverConnection.isOpen() && System.currentTimeMillis() < deadline) {
                    Thread.sleep(10);
                }
                assertFalse(serverConnection.isOpen(),
                        "Server connection should close after the client disconnects.");

                server.update();
                server.update();

                assertEquals(1, connectionChangeEvents.get(), "Disconnected clients should only be removed once.");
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
    @Test
    public void testHostRoleIsFreeAfterTheHostIsDisconnected() {
        int host = server.logOn(new LogOnRequest("Host", null, HOST_TOKEN)).userId();
        Lobby.LogOnResult second = server.logOn(new LogOnRequest("Other", null, HOST_TOKEN));
        assertFalse(second.success());
        assertEquals("A host is already logged on.", second.refusal());

        server.disconnectUser(host);

        Lobby.LogOnResult again = server.logOn(new LogOnRequest("Other", null, HOST_TOKEN));
        assertTrue(again.success(), again.refusal());
        assertEquals(List.of("Other"), server.getConnectedPlayerNames());
        server.joinGame(again.userId(), null);
        server.newGame(new ClasspathScenarioSource().names().getFirst());
        assertEquals(OptionalInt.of(0), server.seatOf(again.userId()));
    }

    /**
     * Tests that a host whose connection drops is removed by the server, so the host role is free
     * again without any call that no message reaches.
     * @throws Exception if the connection test fails.
     */
    @Test
    public void testHostRoleIsFreeAfterTheHostConnectionDrops() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Connection[] clients = new Connection[1];
            ConnectionToClient[] serverSides = new ConnectionToClient[1];
            try {
                connect(executor, listener, clients, serverSides, 0, "Host");
                assertEquals(List.of("Host"), server.getConnectedPlayerNames());
                assertFalse(server.logOn(new LogOnRequest("Other", null, HOST_TOKEN)).success());

                clients[0].close();
                long deadline = System.currentTimeMillis() + 2_000;
                while (serverSides[0].isOpen() && System.currentTimeMillis() < deadline) {
                    Thread.sleep(10);
                }
                server.update();

                assertEquals(List.of(), server.getConnectedPlayerNames());
                assertTrue(server.logOn(new LogOnRequest("Other", null, HOST_TOKEN)).success(),
                        "The host role is free again.");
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
    @Test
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
                    clients[i].sendObject(new LogOnRequest("Name" + i, null, i == 0 ? HOST_TOKEN : null));
                    server.addConnection(serverSides[i]);
                }
                server.joinGame(0, null);
                server.joinGame(1, null);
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
    @Test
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
                    clients[i].sendObject(new LogOnRequest("Name" + i, null, i == 0 ? HOST_TOKEN : null));
                    server.addConnection(serverSides[i]);
                }
                server.joinGame(0, null);
                server.joinGame(1, null);
                server.newGame(new ClasspathScenarioSource().names().getFirst());
                awaitWorld(clients[0], SetWorldCommandToClient.class);
                awaitWorld(clients[1], SetWorldCommandToClient.class);

                clients[0].sendObject(new RequestWorldCommandToServer());

                assertEquals(server.getWorld(), awaitWorld(clients[0], ResyncWorldCommandToClient.class));
                long until = System.currentTimeMillis() + 200;
                while (System.currentTimeMillis() < until) {
                    server.update();
                    for (Serializable message : clients[1].getReceivedObjects()) {
                        assertFalse(message instanceof ResyncWorldCommandToClient
                                        || message instanceof SetWorldCommandToClient,
                                "Only the requesting client gets the world.");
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
    @Test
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
                client.sendObject(new LogOnRequest("Host", null, HOST_TOKEN));
                server.addConnection(serverSide);

                client.sendObject(new NewGameCommandToServer("No such scenario"));
                ShowMessageCommandToClient shown = awaitMessage(client, ShowMessageCommandToClient.class);
                assertTrue(shown.message().startsWith("Could not start a new game from No such scenario"),
                        shown.message());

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
    @Test
    public void testNewGameBlocksServerUpdatesUntilWorldIsInstalled() throws Exception {
        CountDownLatch scenarioLoadStarted = new CountDownLatch(1);
        CountDownLatch allowScenarioLoad = new CountDownLatch(1);
        CountDownLatch updateAttempted = new CountDownLatch(1);
        ClasspathScenarioSource scenarioSource = new ClasspathScenarioSource();
        InMemoryGameStore blockingStore = new InMemoryGameStore() {
            /** Waits until the test permits scenario loading to complete. */
            @Override
            public GameData load(String name) throws IOException {
                scenarioLoadStarted.countDown();
                try {
                    if (!allowScenarioLoad.await(2, TimeUnit.SECONDS)) {
                        throw new IOException("Timed out waiting to release scenario loading.");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Interrupted while waiting to load the scenario.", e);
                }
                return super.load(name);
            }
        };
        TrackingSimulation concurrentSimulation = new TrackingSimulation();
        GameServer concurrentServer =
                new GameServer(blockingStore, concurrentSimulation);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> newGame = executor.submit(() -> concurrentServer.newGame(
                    scenarioSource.names().getFirst()));
            assertTrue(scenarioLoadStarted.await(2, TimeUnit.SECONDS),
                    "New-game setup should start loading the scenario.");

            Future<?> update = executor.submit(() -> {
                updateAttempted.countDown();
                concurrentServer.update();
            });
            assertTrue(updateAttempted.await(2, TimeUnit.SECONDS), "The server update should attempt to run.");
            assertEquals(0, concurrentSimulation.updateCount.get(),
                    "Server updates must wait for the initial world broadcast.");

            allowScenarioLoad.countDown();
            newGame.get(5, TimeUnit.SECONDS);
            update.get(5, TimeUnit.SECONDS);

            assertNotNull(concurrentServer.getWorld(), "New-game setup should install its world.");
            assertEquals(1,
                    concurrentSimulation.updateCount.get(), "The waiting server update should run after game setup.");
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

    /** A simulation that advances a whole year at each update, with the ends of months and years. */
    private static final class YearSimulation implements GameSimulation {

        /** Runs the ticks of a year. */
        @Override
        public void update(UnmodifiableWorld world, MoveReceiver moveReceiver, PlayerMessageReceiver messageReceiver) {
            for (int tick = world.getClock().getTicksPerYear(); tick > 0; tick--) {
                moveReceiver.process(new AdvanceClockMove(Player.AUTHORITATIVE));
                if (world.getClock().isLastTickOfYear()) {
                    YearEndMoves.submitAll(world, moveReceiver, new Random(1));
                }
                if (world.getClock().isLastTickOfMonth()) {
                    MonthEndMoves.submitAll(world, moveReceiver);
                }
            }
        }

        /** Has nothing to restart. */
        @Override
        public void restart() {}
    }
}
