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

import freerails.io.scenario.ClasspathScenarioSource;
import freerails.model.player.Player;
import freerails.model.simulation.Speed;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.game.ChangeGameSpeedMove;
import freerails.network.LogOnResponse;
import freerails.network.AbstractFreerailsServerTestCase;
import freerails.network.message.JoinGameCommandToServer;
import freerails.network.message.LeaveGameCommandToServer;
import freerails.network.message.LoadGameCommandToServer;
import freerails.network.message.NewGameCommandToServer;
import freerails.network.message.PrepareLoadGameCommandToServer;
import freerails.network.message.ReleaseSeatCommandToServer;
import freerails.network.message.RenameCommandToServer;
import freerails.network.message.RequestServerStatsCommandToServer;
import freerails.network.message.SaveGameCommandToServer;
import freerails.network.message.ShutdownCommandToServer;
import freerails.network.message.SetSeatsCommandToClient.Phase;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import freerails.network.message.SetSeatsCommandToClient.State;
import freerails.network.message.SetServerStatsCommandToClient.Stats;
import freerails.util.concurrent.DirectExecutor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests the lobby through the protocol: a local server with a host and guests, who log on, join the
 * game as a second step, start a scenario with open seats, lose their connection and come back with
 * their token, change their name, get released and kicked, and save and load games.
 */
public class LobbyProtocolTest extends AbstractFreerailsServerTestCase {

    private static final String HOST_TOKEN = "host-token";

    @Override
    protected String hostToken() {
        return HOST_TOKEN;
    }

    /**
     * Tests that a wrong host token refuses the log-on, that a second host is refused, and that
     * the host who logs on again with their token replaces their own connection.
     */
    @Test
    public void testHostTokens() {
        ClientSession wrong = new ClientSession("Impostor");
        var refused = wrong.connect(getIpAddress(), getPort(), null, "wrong-token");
        assertFalse(refused.success());
        assertEquals("Incorrect host token.", refused.message());

        ClientSession host = new ClientSession("Host");
        LogOnResponse hostResponse = host.connect(getIpAddress(), getPort(), null, HOST_TOKEN);
        assertTrue(hostResponse.success());
        ClientSession second = new ClientSession("Second");
        var secondRefused = second.connect(getIpAddress(), getPort(), null, HOST_TOKEN);
        assertFalse(secondRefused.success());
        assertEquals("A host is already logged on.", secondRefused.message());

        // The host lost the connection without the server noticing, and logs on again.
        ClientSession again = new ClientSession("Host");
        LogOnResponse back = again.connect(getIpAddress(), getPort(), hostResponse.token(), HOST_TOKEN);
        assertTrue(back.success(), back.message());
        assertTrue(again.isHost());
        again.disconnect();
    }

    /**
     * Tests that the client measures the round trip of a ping and the wait of its messages, also
     * without a game, and that the server measures how fast it answers a move.
     * @throws Exception if waiting is interrupted
     */
    @Test
    public void testLoadOfClientAndServer() throws Exception {
        ClientSession host = new ClientSession("Host");
        Recorder events = listen(host);
        assertEquals(SessionLoad.NONE, host.measureLoad(), "Without a connection there is no load.");
        assertTrue(host.connect(getIpAddress(), getPort(), null, HOST_TOKEN).success());
        long start = System.nanoTime();
        assertTrue(host.measureLoad().roundTripMillis().isEmpty());
        updateUntil(() -> host.measureLoad().roundTripMillis().isPresent(), host);
        double elapsed = (System.nanoTime() - start) / 1e6;
        SessionLoad load = host.measureLoad();
        assertTrue(load.roundTripMillis().getAsDouble() > 0 && load.roundTripMillis().getAsDouble() <= elapsed);
        assertTrue(load.lagMillis().count() > 0);

        host.sendCommand(new JoinGameCommandToServer(null));
        updateUntil(() -> events.seats.size() == 1, host);
        host.sendCommand(new NewGameCommandToServer(new ClasspathScenarioSource().names().getFirst()));
        updateUntil(() -> host.getWorld() != null, host);
        host.applyMove(new ChangeGameSpeedMove(host.getPlayer(), Speed.SLOW));
        updateUntil(() -> {
            host.sendCommand(new RequestServerStatsCommandToServer());
            return events.stats != null && events.stats.load().answeredMoves() == 1;
        }, host);
        assertTrue(events.stats.load().reactionMillis() > 0);
        assertTrue(events.stats.load().maxWaitingMessages() >= 1);
        assertTrue(events.stats.load().updateMillis() > 0);
        host.disconnect();
    }

    /**
     * Tests the whole path of a game: joining as a second step, open seats for a latecomer, a
     * rename, and the return of a user who lost the connection.
     * @throws Exception if waiting is interrupted
     */
    @Test
    public void testJoinStartAndComeBack() throws Exception {
        ClientSession host = new ClientSession("Host");
        ClientSession guest = new ClientSession("Guest");
        Recorder hostEvents = listen(host);
        Recorder guestEvents = listen(guest);
        assertTrue(host.connect(getIpAddress(), getPort(), null, HOST_TOKEN).success());
        LogOnResponse guestResponse = guest.connect(getIpAddress(), getPort(), null, null);
        assertTrue(guestResponse.success());
        assertNotNull(guestResponse.token(), "A new user gets a token.");
        assertTrue(host.isHost());
        assertFalse(guest.isHost());
        updateUntil(() -> "Host".equals(guestEvents.host) && guestEvents.users.equals(List.of("Host", "Guest")),
                host, guest);
        assertNull(host.getWorld(), "Logging on gives no game.");
        assertEquals(Phase.ROSTER, guestEvents.phase);
        assertEquals(List.of(), guestEvents.seats);

        // Joining is a second step; the host joins first, then the guest.
        host.sendCommand(new JoinGameCommandToServer(null));
        updateUntil(() -> hostEvents.seats.size() == 1, host, guest);
        guest.sendCommand(new JoinGameCommandToServer(null));
        updateUntil(() -> guestEvents.seats.size() == 2, host, guest);
        assertTrue(guestEvents.seats.contains(new Seat("Guest", "Guest", State.HELD)));
        assertTrue(guestEvents.seats.contains(new Seat("Host", "Host", State.HELD)));

        // Only the host starts a game.
        String scenario = new ClasspathScenarioSource().names().getFirst();
        guest.sendCommand(new NewGameCommandToServer(scenario));
        updateUntil(() -> !guestEvents.messages.isEmpty(), host, guest);
        assertTrue(guestEvents.messages.getFirst().contains("Only the host"), guestEvents.messages.getFirst());
        host.sendCommand(new NewGameCommandToServer(scenario, 1));
        updateUntil(() -> host.getWorld() != null && guest.getWorld() != null, host, guest);
        assertEquals(0, host.getPlayer().getId());
        assertEquals(1, guest.getPlayer().getId());
        assertEquals(3, host.getWorld().getPlayers().size());
        assertEquals(Phase.RUNNING, hostEvents.phase);
        assertEquals(State.OPEN, hostEvents.seats.get(2).state());

        // A latecomer logs on, has no seat, and takes the open one.
        ClientSession late = new ClientSession("Late");
        Recorder lateEvents = listen(late);
        assertTrue(late.connect(getIpAddress(), getPort(), null, null).success());
        updateUntil(() -> !lateEvents.noSeat.isEmpty(), host, guest, late);
        assertNull(late.getWorld());
        late.sendCommand(new JoinGameCommandToServer(null));
        updateUntil(() -> late.getWorld() != null, host, guest, late);
        assertEquals(2, late.getPlayer().getId());
        assertEquals("Open seat 1", late.getPlayer().getName());

        // A guest changes the name without logging on again; the player changes too.
        guest.sendCommand(new RenameCommandToServer("Guestlet"));
        updateUntil(() -> "Guestlet".equals(guestEvents.name)
                && "Guestlet".equals(guest.getPlayer().getName())
                && "Guestlet".equals(host.getWorld().getPlayer(1).getName()), host, guest, late);
        assertEquals("Guestlet", guest.getPlayerName());
        updateUntil(() -> hostEvents.users.contains("Guestlet"), host, guest, late);

        // The guest loses the connection completely and comes back with the token.
        guest.disconnect();
        updateUntil(() -> hostEvents.seats.get(1).state() == State.RESERVED, host, late);
        assertEquals("Guestlet", hostEvents.seats.get(1).holder());
        ClientSession back = new ClientSession("Guestlet");
        Recorder backEvents = listen(back);
        assertTrue(back.connect(getIpAddress(), getPort(), guestResponse.token(), null).success());
        updateUntil(() -> back.getWorld() != null, host, late, back);
        assertEquals(1, back.getPlayer().getId());
        assertEquals("Guestlet", back.getPlayer().getName());
        assertEquals(State.HELD, backEvents.seats.get(1).state());
        updateUntil(() -> hostEvents.seats.get(1).state() == State.HELD, host, late, back);

        // The statistics are for the host only.
        back.sendCommand(new RequestServerStatsCommandToServer());
        updateUntil(() -> backEvents.messages.size() == 1, host, late, back);
        assertTrue(backEvents.messages.getFirst().contains("Only the host"), backEvents.messages.getFirst());
        assertNull(backEvents.stats);
        host.sendCommand(new RequestServerStatsCommandToServer());
        updateUntil(() -> hostEvents.stats != null, host, late, back);
        Stats stats = hostEvents.stats;
        assertEquals(3, stats.users());
        assertTrue(stats.gameRunning());
        assertEquals(3, stats.players());
        assertEquals(3, stats.heldSeats());
        assertEquals(0, stats.openSeats());
        assertTrue(stats.usedMemoryBytes() > 0);
        assertTrue(stats.usedMemoryBytes() <= stats.maxMemoryBytes());
    }

    /**
     * Tests that the host releases and kicks users from their seats, that a kicked user may not
     * take the seat again, and that a user who leaves opens the seat.
     * @throws Exception if waiting is interrupted
     */
    @Test
    public void testReleaseKickAndLeave() throws Exception {
        ClientSession host = new ClientSession("Host");
        ClientSession guest = new ClientSession("Guest");
        Recorder hostEvents = listen(host);
        Recorder guestEvents = listen(guest);
        assertTrue(host.connect(getIpAddress(), getPort(), null, HOST_TOKEN).success());
        assertTrue(guest.connect(getIpAddress(), getPort(), null, null).success());
        host.sendCommand(new JoinGameCommandToServer(null));
        updateUntil(() -> hostEvents.seats.size() == 1, host, guest);
        guest.sendCommand(new JoinGameCommandToServer(null));
        updateUntil(() -> hostEvents.seats.size() == 2, host, guest);
        host.sendCommand(new NewGameCommandToServer(new ClasspathScenarioSource().names().getFirst()));
        updateUntil(() -> host.getWorld() != null && guest.getWorld() != null, host, guest);

        // A guest may not release; the host kicks the guest.
        guest.sendCommand(new ReleaseSeatCommandToServer("Host", false));
        updateUntil(() -> !guestEvents.messages.isEmpty(), host, guest);
        assertTrue(guestEvents.messages.getFirst().contains("Only the host"), guestEvents.messages.getFirst());
        host.sendCommand(new ReleaseSeatCommandToServer("Guest", true));
        updateUntil(() -> !guestEvents.noSeat.isEmpty(), host, guest);
        assertTrue(guestEvents.noSeat.getFirst().contains("removed you"), guestEvents.noSeat.getFirst());
        updateUntil(() -> hostEvents.seats.get(1).state() == State.OPEN, host, guest);

        // The kicked guest may not return; after a release, the guest may.
        guest.sendCommand(new JoinGameCommandToServer("Guest"));
        updateUntil(() -> guestEvents.messages.size() == 2, host, guest);
        assertTrue(guestEvents.messages.get(1).contains("removed you"), guestEvents.messages.get(1));

        // A user who leaves has no seat; the seat is open at once.
        host.sendCommand(new LeaveGameCommandToServer());
        updateUntil(() -> hostEvents.seats.getFirst().state() == State.OPEN, host, guest);
        host.sendCommand(new JoinGameCommandToServer("Host"));
        updateUntil(() -> hostEvents.seats.getFirst().state() == State.HELD, host, guest);
    }

    /**
     * Tests that the host may ask for a shutdown but this server, which has no owner that allows
     * it, refuses, and that a guest is refused as not the host.
     * @throws Exception if waiting is interrupted
     */
    @Test
    public void testShutdownIsRefusedWithoutAnOwner() throws Exception {
        ClientSession host = new ClientSession("Host");
        ClientSession guest = new ClientSession("Guest");
        Recorder hostEvents = listen(host);
        Recorder guestEvents = listen(guest);
        assertTrue(host.connect(getIpAddress(), getPort(), null, HOST_TOKEN).success());
        assertTrue(guest.connect(getIpAddress(), getPort(), null, null).success());

        guest.sendCommand(new ShutdownCommandToServer());
        host.sendCommand(new ShutdownCommandToServer());
        updateUntil(() -> !guestEvents.messages.isEmpty() && !hostEvents.messages.isEmpty(), host, guest);
        assertTrue(guestEvents.messages.getFirst().contains("Only the host"), guestEvents.messages.getFirst());
        assertTrue(hostEvents.messages.getFirst().contains("cannot be shut down"), hostEvents.messages.getFirst());
    }

    /**
     * Tests that a saved game keeps who held its seats, so that they hold them again when they log
     * on with their token, and that others take the seats that nobody holds in a prepared game.
     * @throws Exception if waiting is interrupted
     */
    @Test
    public void testSavedGameRemembersTheSeats() throws Exception {
        ClientSession host = new ClientSession("Host");
        ClientSession guest = new ClientSession("Guest");
        Recorder hostEvents = listen(host);
        Recorder guestEvents = listen(guest);
        assertTrue(host.connect(getIpAddress(), getPort(), null, HOST_TOKEN).success());
        LogOnResponse guestResponse = guest.connect(getIpAddress(), getPort(), null, null);
        host.sendCommand(new JoinGameCommandToServer(null));
        updateUntil(() -> hostEvents.seats.size() == 1, host, guest);
        guest.sendCommand(new JoinGameCommandToServer(null));
        updateUntil(() -> hostEvents.seats.size() == 2, host, guest);
        host.sendCommand(new NewGameCommandToServer(new ClasspathScenarioSource().names().getFirst()));
        updateUntil(() -> host.getWorld() != null && guest.getWorld() != null, host, guest);
        UnmodifiableWorld started = guest.getWorld();
        host.sendCommand(new SaveGameCommandToServer("lobby"));
        updateUntil(() -> guestEvents.savedGames.contains("lobby"), host, guest);

        // The guest leaves the server; another user logs on while the host prepares the game.
        guest.disconnect();
        ClientSession other = new ClientSession("Other");
        Recorder otherEvents = listen(other);
        assertTrue(other.connect(getIpAddress(), getPort(), null, null).success());
        host.sendCommand(new PrepareLoadGameCommandToServer("lobby"));
        updateUntil(() -> otherEvents.phase == Phase.PREPARED && otherEvents.seats.size() == 2, host, other);
        assertEquals("lobby", otherEvents.savedGame);
        assertEquals(State.RESERVED, otherEvents.seats.get(1).state());

        // The seat of the guest is reserved: the other user cannot take it, the host releases it.
        other.sendCommand(new JoinGameCommandToServer("Guest"));
        updateUntil(() -> !otherEvents.messages.isEmpty(), host, other);
        assertTrue(otherEvents.messages.getFirst().contains("taken by"), otherEvents.messages.getFirst());
        host.sendCommand(new ReleaseSeatCommandToServer("Guest", false));
        updateUntil(() -> otherEvents.seats.get(1).state() == State.OPEN, host, other);
        other.sendCommand(new JoinGameCommandToServer("Guest"));
        updateUntil(() -> otherEvents.seats.get(1).state() == State.HELD, host, other);
        host.sendCommand(new LoadGameCommandToServer("lobby"));
        updateUntil(() -> other.getWorld() != null, host, other);

        Player player = other.getPlayer();
        assertEquals(1, player.getId());
        assertEquals("Guest", player.getName());
        assertNotSame(started, other.getWorld());
        assertEquals(Phase.RUNNING, otherEvents.phase);

        // The first guest's token owns nothing now.
        ClientSession first = new ClientSession("Guest");
        LogOnResponse again = first.connect(getIpAddress(), getPort(), guestResponse.token(), null);
        assertTrue(again.success(), "A token that owns no seat logs on as a new user.");
        assertEquals(guestResponse.token(), again.token(), "The user keeps the token.");
        first.disconnect();
    }

    /**
     * Subscribes a recorder that is called on the calling thread.
     *
     * @param session the session
     * @return the recorder
     */
    private static Recorder listen(ClientSession session) {
        Recorder recorder = new Recorder();
        session.subscribe(recorder, DirectExecutor.INSTANCE);
        return recorder;
    }

    /**
     * Updates the server and the sessions until a condition holds.
     *
     * @param condition the condition
     * @param sessions the sessions
     * @throws InterruptedException if interrupted while waiting
     */
    private void updateUntil(BooleanSupplier condition, ClientSession... sessions) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                fail("Timed out waiting for the clients.");
            }
            server.update();
            Arrays.stream(sessions).forEach(ClientSession::update);
            Thread.sleep(10);
        }
    }

    /** Records what a session tells it. */
    private static final class Recorder implements SessionListener {
        private final List<String> messages = new ArrayList<>();
        private final List<String> noSeat = new ArrayList<>();
        private List<String> users = List.of();
        private String host;
        private String name;
        private Phase phase;
        private String savedGame;
        private List<Seat> seats = List.of();
        private List<String> savedGames = List.of();
        private Stats stats;

        @Override
        public void serverMessage(String message) {
            messages.add(message);
        }

        @Override
        public void seatLost(String message) {
            noSeat.add(message);
        }

        @Override
        public void gameListsChanged(List<String> scenarios, List<String> saved) {
            savedGames = saved;
        }

        @Override
        public void connectedPlayersChanged(List<String> playerNames, String hostName) {
            users = List.copyOf(playerNames);
            host = hostName;
        }

        @Override
        public void seatsChanged(Phase newPhase, String saved, List<Seat> newSeats) {
            phase = newPhase;
            savedGame = saved;
            seats = List.copyOf(newSeats);
        }

        @Override
        public void nameChanged(String newName) {
            name = newName;
        }

        @Override
        public void serverStatsChanged(Stats newStats) {
            stats = newStats;
        }
    }
}
