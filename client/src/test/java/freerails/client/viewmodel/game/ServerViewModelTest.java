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

package freerails.client.viewmodel.game;

import freerails.client.i18n.Messages;
import freerails.client.service.game.ServerCommands;
import freerails.client.viewmodel.TestGame;
import freerails.network.message.CommandToServer;
import freerails.network.message.JoinGameCommandToServer;
import freerails.network.message.LoadGameCommandToServer;
import freerails.network.message.NewGameCommandToServer;
import freerails.network.message.ReleaseSeatCommandToServer;
import freerails.network.message.RenameCommandToServer;
import freerails.network.message.RequestServerStatsCommandToServer;
import freerails.network.message.SetSeatsCommandToClient.Phase;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import freerails.network.message.SetSeatsCommandToClient.State;
import freerails.network.message.ShutdownCommandToServer;
import javafx.beans.property.SimpleBooleanProperty;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests what the server console and the lobby ask of the server, and the texts of the seats. */
public class ServerViewModelTest {

    private static final Seat OPEN = new Seat("Anna", null, State.OPEN);
    private static final Seat HELD = new Seat("Ben", "Ben", State.HELD);
    private static final Seat RESERVED = new Seat("Cleo", "Dora", State.RESERVED);
    private static final Seat COMPUTER = new Seat("Robot", null, State.COMPUTER);

    private TestGame game;
    private ServerViewModel server;

    /** Creates the view model of the host. */
    @BeforeEach
    protected void setUp() {
        game = new TestGame();
        server = new ServerViewModel(new ServerCommands(game.session, TestGame.GAME),
                new SimpleBooleanProperty(true), TestGame.UI, game.errors::add);
    }

    /** Every seat but those of the computer can be released, with or without shutting the user out. */
    @Test
    public void testReleasesSeats() {
        for (Seat seat : List.of(OPEN, HELD, RESERVED)) {
            server.release(seat);
            assertSent(new ReleaseSeatCommandToServer(seat.playerName(), false));
            server.kick(seat);
            assertSent(new ReleaseSeatCommandToServer(seat.playerName(), true));
        }
        for (Seat seat : new Seat[] {COMPUTER, null}) {
            server.release(seat);
            server.kick(seat);
            assertSent();
        }
    }

    /** Only open seats can be taken, and only of a prepared or running game. */
    @Test
    public void testTakesSeats() {
        server.take(OPEN);
        assertRefused("console.no_seat_selected");

        for (Phase phase : new Phase[] {Phase.PREPARED, Phase.RUNNING}) {
            server.seatsChanged(phase, null, List.of(OPEN, HELD, RESERVED, COMPUTER));
            server.take(OPEN);
            assertSent(new JoinGameCommandToServer("Anna"));
            for (Seat seat : new Seat[] {HELD, RESERVED, COMPUTER, null}) {
                server.take(seat);
                assertRefused("console.no_seat_selected");
            }
        }
    }

    /** A new name must not be blank. */
    @Test
    public void testRenames() {
        server.rename(" Emil ");
        assertSent(new RenameCommandToServer("Emil"));
        for (String name : new String[] {null, "", "  "}) {
            server.rename(name);
            assertRefused("console.no_name");
        }
    }

    /** A saved game goes before a scenario. */
    @Test
    public void testStartsGames() {
        server.start("Scenario", "Saved", 2, 1);
        assertSent(new LoadGameCommandToServer("Saved"));
        server.start("Scenario", null, 2, 1);
        assertSent(new NewGameCommandToServer("Scenario", 2, 1));
        server.start(null, null, 2, 1);
        assertRefused("console.no_game_selected");
    }

    /** The host can ask for the statistics and shut the server down. */
    @Test
    public void testStatisticsAndShutdown() {
        server.refreshStats();
        assertSent(new RequestServerStatsCommandToServer());
        server.shutdownServer();
        assertSent(new ShutdownCommandToServer());
    }

    /** The text of a seat says who has it, if that is not clear from the player's name. */
    @Test
    public void testSeatLabels() {
        assertEquals("Anna — open", SeatLabels.of(OPEN));
        assertEquals("Robot — computer", SeatLabels.of(COMPUTER));
        assertEquals("Ben", SeatLabels.of(HELD));
        assertEquals("Ben", SeatLabels.of(new Seat("Ben", "ben", State.HELD)));
        assertEquals("Ben", SeatLabels.of(new Seat("Ben", null, State.HELD)));
        assertEquals("Ben — held by Emil", SeatLabels.of(new Seat("Ben", "Emil", State.HELD)));
        assertEquals("Cleo — reserved for Dora (not connected)", SeatLabels.of(RESERVED));
        assertEquals("Cleo — reserved for a user who is not connected",
                SeatLabels.of(new Seat("Cleo", null, State.RESERVED)));

        assertEquals("Ben (host)", SeatLabels.of(HELD, "ben"));
        assertEquals("Ben", SeatLabels.of(HELD, "Anna"));
        assertEquals("Anna — open", SeatLabels.of(OPEN, null));
        assertEquals("Ben (host)", SeatLabels.user("Ben", "Ben"));
        assertEquals("Ben", SeatLabels.user("Ben", null));
    }

    /** Checks the commands sent since the last check, and that there were no errors. */
    private void assertSent(CommandToServer... commands) {
        assertEquals(List.of(commands), game.session.commands);
        assertEquals(List.of(), game.errors);
        game.session.commands.clear();
    }

    /** Checks that the user got this error and nothing was sent. */
    private void assertRefused(String key) {
        assertEquals(List.of(Messages.text(key)), game.errors);
        assertEquals(List.of(), game.session.commands);
        game.errors.clear();
    }
}
