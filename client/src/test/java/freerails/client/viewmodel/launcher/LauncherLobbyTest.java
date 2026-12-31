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

package freerails.client.viewmodel.launcher;

import freerails.client.audio.SoundService;
import freerails.client.runtime.GameClient;
import freerails.client.service.host.LocalServer;
import freerails.client.service.host.RunningServer;
import freerails.client.settings.ClientSettings;
import freerails.client.settings.ServerTokens;
import freerails.client.viewmodel.game.GameViewModel;
import freerails.client.viewmodel.launcher.LauncherViewModel.Step;
import freerails.client.viewmodel.map.GameOptions;
import freerails.network.AbstractFreerailsServerTestCase;
import freerails.client.viewmodel.game.ServerViewModel;
import freerails.network.message.SetSeatsCommandToClient.State;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import freerails.network.message.SetSeatsCommandToClient.Phase;
import freerails.network.message.SetServerStatsCommandToClient.Load;
import freerails.network.message.SetServerStatsCommandToClient.Stats;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests the launcher from connecting to a server through its lobby to the start of the game.
 */
public class LauncherLobbyTest extends AbstractFreerailsServerTestCase {

    private static final String HOST_TOKEN = "secret";

    private final Queue<Runnable> uiTasks = new ConcurrentLinkedQueue<>();
    private final List<String> serverCalls = new ArrayList<>();
    private final List<LauncherViewModel> launchers = new ArrayList<>();
    private final ServerTokens tokens = ServerTokens.inMemory();

    @Override
    protected String hostToken() {
        return HOST_TOKEN;
    }

    @AfterEach
    @Override
    protected void tearDown() throws Exception {
        launchers.forEach(LauncherViewModel::stop);
        super.tearDown();
    }

    /**
     * Creates a launcher.
     *
     * @param name the player's name
     * @param localServer the server the launcher starts, or {@code null}
     * @param runningServer looks up the server another process runs, or {@code null}
     * @param serverRole whether the application was started to run a server
     * @return the launcher, which is stopped after the test
     */
    private LauncherViewModel launcher(String name, LocalServer localServer,
                                       Supplier<Optional<RunningServer>> runningServer, boolean serverRole) {
        LauncherViewModel launcher = new LauncherViewModel(localServer, runningServer, tokens, serverRole,
                ClientSettings.defaults(), settings -> {},
                player -> new GameViewModel(new GameClient(player, SoundService.SILENT), new GameOptions(), uiTasks::add),
                uiTasks::add);
        launcher.form().playerNameProperty().set(name);
        launchers.add(launcher);
        return launcher;
    }

    /**
     * Connects the launcher of a user who starts a server.
     *
     * @param serverRole whether the application was started to run a server
     * @return the launcher in the lobby, whose user is the host
     * @throws InterruptedException if the thread is interrupted
     */
    private LauncherViewModel host(boolean serverRole) throws InterruptedException {
        LauncherViewModel host = launcher("Alice", new TestServer(), null, serverRole);
        host.connect();
        pumpUntil(() -> host.startEnabledProperty().get());
        return host;
    }

    /**
     * Connects the launcher of a guest, who enters the address of the server.
     *
     * @return the launcher in the lobby
     * @throws InterruptedException if the thread is interrupted
     */
    private LauncherViewModel guest() throws InterruptedException {
        LauncherViewModel guest = launcher("Bob", null, null, false);
        guest.form().remoteHostProperty().set("localhost");
        guest.form().remotePortProperty().set(String.valueOf(getPort()));
        guest.connect();
        pumpUntil(() -> guest.currentStepProperty().get() == Step.LOBBY);
        return guest;
    }

    /** Tests that whoever starts a server plays on it and needs only to connect and to start. */
    @Test
    public void testPlaysOnTheOwnServer() throws InterruptedException {
        LauncherViewModel host = host(false);
        pumpUntil(() -> host.playingProperty().get());
        assertEquals(List.of(), host.lobby().usersWithoutSeat());
        assertNotNull(host.choice().selectedScenarioProperty().get());
        assertEquals("", host.startWarning());

        host.startGame();
        pumpUntil(() -> host.finishedProperty().get());
        assertNotNull(host.gameProperty().get().viewModelsProperty().get());
    }

    /** Tests that a guest only watches the lobby until they want to play, and waits for the host. */
    @Test
    public void testGuestJoinsTheGame() throws InterruptedException {
        LauncherViewModel host = host(false);
        LauncherViewModel guest = guest();
        pumpUntil(() -> guest.lobbyTextProperty().get().equals("Waiting for Alice to start the game."));
        pumpUntil(() -> guest.lobby().usersWithoutSeat().equals(List.of("Bob")));
        assertFalse(guest.playingProperty().get());
        assertFalse(guest.startEnabledProperty().get());
        assertFalse(guest.lobbyHostProperty().get());

        guest.setPlaying(true);
        pumpUntil(() -> guest.playingProperty().get());
        guest.setPlaying(false);
        pumpUntil(() -> !guest.playingProperty().get());
        guest.setPlaying(true);
        pumpUntil(() -> guest.playingProperty().get());

        host.startGame();
        pumpUntil(() -> host.finishedProperty().get() && guest.finishedProperty().get());
    }

    /**
     * Tests that a host who does not play stays in the lobby while the game runs, that others can
     * take an open seat, and that the host can do so later, too.
     */
    @Test
    public void testHostsWithoutPlaying() throws InterruptedException {
        LauncherViewModel host = host(true);
        assertFalse(host.playingProperty().get(), "The server role does not play on its own.");
        host.extraSeatsProperty().set(2);
        host.startGame();
        pumpUntil(() -> host.lobby().phaseProperty().get() == Phase.RUNNING);
        pumpUntil(() -> host.lobbyTextProperty().get().startsWith("The game is running."));
        assertFalse(host.finishedProperty().get());
        assertEquals("", host.statusProperty().get(), "Not playing is no problem to report.");
        assertFalse(host.startWarning().isEmpty());
        assertEquals("This stops your server and ends the running game.", host.disconnectWarning());

        LauncherViewModel guest = guest();
        pumpUntil(() -> guest.lobbyTextProperty().get().startsWith("A game is running."));
        assertFalse(guest.finishedProperty().get());
        guest.setPlaying(true);
        pumpUntil(() -> guest.finishedProperty().get());
        pumpUntil(() -> host.lobby().users().size() == 2);
        assertEquals("This stops your server and disconnects another user.", host.disconnectWarning());

        host.setPlaying(true);
        pumpUntil(() -> host.finishedProperty().get());
    }

    /** Tests that the host adds computer-controlled railroads, whose seats nobody can take or release. */
    @Test
    public void testAddsComputerRailroads() throws InterruptedException {
        LauncherViewModel host = host(false);
        pumpUntil(() -> host.playingProperty().get());
        host.computerRailroadsProperty().set(2);
        host.startGame();
        pumpUntil(() -> host.lobby().phaseProperty().get() == Phase.RUNNING);

        List<Seat> seats = List.copyOf(host.lobby().seats());
        assertEquals(List.of(State.HELD, State.COMPUTER, State.COMPUTER), seats.stream().map(Seat::state).toList());
        assertTrue(ServerViewModel.canRelease(seats.get(0)));
        assertFalse(ServerViewModel.canRelease(seats.get(1)));
        assertFalse(seats.get(1).isOpen());
    }

    /** Tests that the lobby notices a game that runs without any seat. */
    @Test
    public void testStartsAGameWithoutSeats() throws InterruptedException {
        LauncherViewModel host = host(false);
        pumpUntil(() -> host.playingProperty().get());
        host.setPlaying(false);
        pumpUntil(() -> !host.playingProperty().get());

        host.startGame();
        pumpUntil(() -> host.lobbyTextProperty().get().startsWith("The game is running."));
        assertFalse(host.finishedProperty().get());
        host.setPlaying(true);
        pumpUntil(() -> host.statusProperty().get().contains("There is no open seat."));
        assertFalse(host.playingProperty().get());
    }

    /**
     * Tests that a user who plays gets an open seat of each saved game the host selects, and still
     * plays when the host starts a new game after all.
     */
    @Test
    public void testPlaysInTheSelectedSavedGame() throws InterruptedException {
        LauncherViewModel host = host(true);
        host.extraSeatsProperty().set(1);
        host.startGame();
        pumpUntil(() -> host.lobby().phaseProperty().get() == Phase.RUNNING);
        host.gameProperty().get().files().save("first");
        host.gameProperty().get().files().save("second");
        pumpUntil(() -> host.choice().savedGames().size() == 2);

        host.choice().selectedSavedGameProperty().set("first");
        pumpUntil(() -> "first".equals(host.lobby().preparedGameProperty().get()));
        assertFalse(host.playingProperty().get());
        assertFalse(host.startWarning().isEmpty(), "The running game goes on.");
        host.setPlaying(true);
        pumpUntil(() -> host.playingProperty().get());

        host.choice().selectedSavedGameProperty().set("second");
        pumpUntil(() -> "second".equals(host.lobby().preparedGameProperty().get()) && host.playingProperty().get());

        host.choice().selectedScenarioProperty().set(host.choice().scenarios().getFirst());
        host.startGame();
        pumpUntil(() -> host.finishedProperty().get());
        assertEquals(List.of("Alice"), host.lobby().seats().stream().map(Seat::playerName).limit(1).toList());
    }

    /** Tests that the host starts a new game from the position of a saved game, with more seats. */
    @Test
    public void testStartsASavedGameAsANewGame() throws InterruptedException {
        LauncherViewModel host = host(false);
        assertFalse(host.startAsNewEnabledProperty().get(), "A scenario is selected.");
        host.extraSeatsProperty().set(0);
        host.startGame();
        pumpUntil(() -> host.lobby().phaseProperty().get() == Phase.RUNNING);
        host.gameProperty().get().files().save("position");
        pumpUntil(() -> host.choice().savedGames().contains("position"));

        host.choice().selectedSavedGameProperty().set("position");
        pumpUntil(() -> "position".equals(host.lobby().preparedGameProperty().get()));
        assertTrue(host.startAsNewEnabledProperty().get());
        host.extraSeatsProperty().set(2);
        host.startAsNewGame();
        pumpUntil(() -> host.lobby().phaseProperty().get() == Phase.RUNNING);

        assertEquals(List.of("Alice", "Open seat 1", "Open seat 2"),
                host.lobby().seats().stream().map(Seat::playerName).toList());
        assertTrue(host.playingProperty().get());
    }

    /** Tests that a user can disconnect, which stops their server, and connect again. */
    @Test
    public void testDisconnectsAndConnectsAgain() throws InterruptedException {
        LauncherViewModel host = host(false);
        GameViewModel first = host.gameProperty().get();

        host.disconnect();
        pumpUntil(() -> !host.busyProperty().get());
        assertEquals(Step.CONNECT, host.currentStepProperty().get());
        assertEquals(List.of("start", "stop"), serverCalls);
        assertNull(host.lobby());
        assertFalse(host.playingProperty().get());
        assertEquals("", host.statusProperty().get());
        pumpUntil(() -> server.getConnectedPlayerNames().isEmpty());

        host.connect();
        pumpUntil(() -> host.playingProperty().get());
        assertNotSame(first, host.gameProperty().get());
        host.startGame();
        pumpUntil(() -> host.finishedProperty().get());
    }

    /** Tests that a guest who disconnects stops no server. */
    @Test
    public void testGuestDisconnects() throws InterruptedException {
        LauncherViewModel guest = guest();
        assertEquals("", guest.disconnectWarning());

        guest.disconnect();

        assertEquals(Step.CONNECT, guest.currentStepProperty().get());
        assertTrue(guest.connectEnabledProperty().get());
        assertEquals(List.of(), serverCalls);
    }

    /** Tests that a server that was started but refuses the user is stopped again. */
    @Test
    public void testStopsAServerThatCannotBeJoined() throws InterruptedException {
        LauncherViewModel host = launcher("x".repeat(100), new TestServer(), null, false);

        host.connect();
        pumpUntil(() -> !host.busyProperty().get());

        assertEquals(Step.CONNECT, host.currentStepProperty().get());
        assertTrue(host.statusProperty().get().contains("longer than"), host.statusProperty().get());
        assertEquals(List.of("start", "stop"), serverCalls);
    }

    /** Tests that the user is the host of their own headless server. */
    @Test
    public void testJoinsTheOwnHeadlessServerAsHost() throws InterruptedException {
        LauncherViewModel launcher = launcher("Alice", null,
                () -> Optional.of(new RunningServer(getPort(), HOST_TOKEN, false)), false);

        launcher.connect();
        pumpUntil(() -> launcher.lobbyHostProperty().get());
        assertTrue(tokens.get("127.0.0.1", getPort()).isPresent());
        assertEquals("", launcher.disconnectWarning(), "The server stays when the launcher closes.");
    }

    /**
     * Tests that a second window of the user joins the server of the first as another user, although
     * both know the token the server gave the first, and leaves that token alone; also when the user
     * enters the address.
     */
    @Test
    public void testSecondWindowDoesNotReplaceTheFirst() throws InterruptedException {
        LauncherViewModel first = host(false);
        Optional<String> kept = tokens.get("127.0.0.1", getPort());
        assertTrue(kept.isPresent());
        LauncherViewModel second = launcher("Bob", null,
                () -> Optional.of(new RunningServer(getPort(), HOST_TOKEN, true)), false);
        second.connect();
        pumpUntil(() -> first.lobby().users().equals(List.of("Alice", "Bob")));
        pumpUntil(() -> second.currentStepProperty().get() == Step.LOBBY);
        second.disconnect();
        pumpUntil(() -> first.lobby().users().equals(List.of("Alice")));

        second.form().serverChoiceProperty().set(ServerChoice.OTHER_SERVER);
        second.form().remoteHostProperty().set("127.0.0.1");
        second.form().remotePortProperty().set(String.valueOf(getPort()));
        second.connect();
        pumpUntil(() -> first.lobby().users().equals(List.of("Alice", "Bob")));
        assertEquals(kept, tokens.get("127.0.0.1", getPort()));
    }

    /** Tests that the memory of a server the launcher started says that it includes the client's. */
    @Test
    public void testMemoryOfAStartedServerIncludesTheClient() throws InterruptedException {
        LauncherViewModel host = host(false);

        host.lobby().serverStatsChanged(new Stats(0, 1, 1, false, 0, 0, 0, 0, 0, 1, -1, 0, 0, Load.NONE));
        assertEquals("0 of 0 MB (including this client)",
                host.lobby().statisticsProperty().get().stream()
                        .filter(statistic -> statistic.label().equals("Java memory")).findFirst().orElseThrow().value());
    }

    /**
     * Lets the server and the user interface work until a condition holds.
     *
     * @param condition the condition
     * @throws InterruptedException if the thread is interrupted
     */
    private void pumpUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 10_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                fail("Timed out.");
            }
            server.update();
            for (Runnable task = uiTasks.poll(); task != null; task = uiTasks.poll()) {
                task.run();
            }
            Thread.sleep(10);
        }
    }

    /** Pretends to start and stop the server of this test, which runs all the time. */
    private final class TestServer implements LocalServer {

        @Override
        public CompletableFuture<Started> start(int port, boolean openToNetwork) {
            serverCalls.add("start");
            return CompletableFuture.completedFuture(new Started(getPort(), HOST_TOKEN));
        }

        @Override
        public CompletableFuture<Void> stop() {
            serverCalls.add("stop");
            return CompletableFuture.completedFuture(null);
        }
    }
}
