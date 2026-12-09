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
import freerails.model.world.UnmodifiableWorld;
import freerails.network.AbstractFreerailsServerTestCase;
import freerails.network.message.ClaimSeatCommandToServer;
import freerails.network.message.LoadGameCommandToServer;
import freerails.network.message.NewGameCommandToServer;
import freerails.network.message.PrepareLoadGameCommandToServer;
import freerails.network.message.SaveGameCommandToServer;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import freerails.util.concurrent.DirectExecutor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Tests the lobby through the protocol: a local server with a host and a guest, who log on, start
 * a scenario, save it, and load it again through prepared and claimed seats.
 */
public class LobbyProtocolTest extends AbstractFreerailsServerTestCase {

    private static final String HOST_TOKEN = "host-token";

    @Override
    protected String hostToken() {
        return HOST_TOKEN;
    }

    /** Tests that a wrong host token refuses the log-on and a second host is refused. */
    public void testWrongAndSecondHostTokensAreRefused() {
        ClientSession wrong = new ClientSession("Impostor");
        var refused = wrong.connect(getIpAddress(), getPort(), "secret", "wrong-token");
        assertFalse(refused.success());
        assertEquals("Incorrect host token.", refused.message());

        ClientSession host = new ClientSession("Host");
        assertTrue(host.connect(getIpAddress(), getPort(), "secret", HOST_TOKEN).success());
        ClientSession second = new ClientSession("Second");
        var secondRefused = second.connect(getIpAddress(), getPort(), "secret", HOST_TOKEN);
        assertFalse(secondRefused.success());
        assertEquals("A host is already logged on.", secondRefused.message());
        host.disconnect();
    }

    /**
     * Tests that the host starts a scenario that seats both users, and that a saved game prepared by
     * the host seats a guest who claimed a seat of another name.
     *
     * @throws Exception if waiting is interrupted
     */
    public void testHostStartsAndLoadsGamesThroughTheProtocol() throws Exception {
        ClientSession host = new ClientSession("Host");
        ClientSession guest = new ClientSession("Guest");
        Recorder hostEvents = listen(host);
        Recorder guestEvents = listen(guest);
        assertTrue(host.connect(getIpAddress(), getPort(), "secret", HOST_TOKEN).success());
        assertTrue(guest.connect(getIpAddress(), getPort(), "secret").success());
        assertTrue(host.isHost());
        assertFalse(guest.isHost());
        updateUntil(() -> "Host".equals(guestEvents.host) && guestEvents.users.equals(List.of("Host", "Guest")),
                host, guest);

        // The guest may not start a game; the host may.
        String scenario = new ClasspathScenarioSource().names().getFirst();
        guest.sendCommand(new NewGameCommandToServer(scenario));
        updateUntil(() -> !guestEvents.messages.isEmpty(), host, guest);
        assertTrue(guestEvents.messages.getFirst(), guestEvents.messages.getFirst().contains("Only the host"));
        host.sendCommand(new NewGameCommandToServer(scenario));
        updateUntil(() -> host.getWorld() != null && guest.getWorld() != null, host, guest);
        assertEquals(0, host.getPlayer().getId());
        assertEquals("Host", host.getPlayer().getName());
        assertEquals(1, guest.getPlayer().getId());
        UnmodifiableWorld started = guest.getWorld();

        host.sendCommand(new SaveGameCommandToServer("lobby"));
        updateUntil(() -> guestEvents.savedGames.contains("lobby"),
                host, guest);

        // The guest leaves; another user claims the guest's seat with its password.
        guest.disconnect();
        ClientSession other = new ClientSession("Other");
        Recorder otherEvents = listen(other);
        assertTrue(other.connect(getIpAddress(), getPort(), "secret").success());
        host.sendCommand(new PrepareLoadGameCommandToServer("lobby"));
        updateUntil(() -> otherEvents.seats.size() == 2, host, other);
        assertEquals(new Seat("Host", "Host"), otherEvents.seats.getFirst());
        assertNull(otherEvents.seats.get(1).holder());

        other.sendCommand(new ClaimSeatCommandToServer("Guest"));
        updateUntil(() -> "Other".equals(otherEvents.seats.get(1).holder()), host, other);
        host.sendCommand(new LoadGameCommandToServer("lobby"));
        updateUntil(() -> otherEvents.worlds > 0, host, other);

        Player player = other.getPlayer();
        assertEquals(1, player.getId());
        assertEquals("Guest", player.getName());
        assertNotSame(started, other.getWorld());
        assertEquals(List.of(), otherEvents.seats);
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
        private List<String> users = List.of();
        private String host;
        private List<Seat> seats = List.of();
        private List<String> savedGames = List.of();
        private int worlds;

        @Override
        public void worldInstalled(UnmodifiableWorld world, Player player, boolean resynchronized) {
            worlds++;
        }

        @Override
        public void serverMessage(String message) {
            messages.add(message);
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
        public void seatsChanged(String savedGame, List<Seat> newSeats) {
            seats = List.copyOf(newSeats);
        }
    }
}
