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

import freerails.network.message.SetSeatsCommandToClient;
import freerails.network.message.SetSeatsCommandToClient.Phase;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import freerails.network.message.SetSeatsCommandToClient.State;
import freerails.server.storage.PlayerAccount;
import freerails.util.TestUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the {@link Lobby}: log-ons with tokens, the host, joining, and the seats of new and loaded
 * games.
 */
public class LobbyTest {

    private Lobby lobby;

    /**
     * Creates an empty lobby.
     *
     * @throws Exception if the set up fails
     */
    @BeforeEach
    protected void setUp() throws Exception {
        lobby = new Lobby();
    }

    /**
     * Logs on a new user.
     *
     * @param name the name
     * @return the result
     */
    private Lobby.LogOnResult logOn(String name) {
        Lobby.LogOnResult result = lobby.logOn(name, null, null);
        assertTrue(result.success(), result.refusal());
        return result;
    }

    /** Tests that user ids follow the creation of users and that a name is used only once, ignoring case. */
    @Test
    public void testLogOn() {
        assertEquals(0, logOn("Anna").userId());
        assertEquals(1, logOn("Ben").userId());
        Lobby.LogOnResult again = lobby.logOn("anna", null, null);
        assertFalse(again.success());
        assertEquals("That name is already taken.", again.refusal());
        assertEquals(List.of("Anna", "Ben"), lobby.userNames());

        assertTrue(lobby.logOff(0));
        assertFalse(lobby.logOff(0));
        assertEquals(2, logOn("Anna").userId(), "Ids are not reused.");
        assertEquals(List.of(1, 2), lobby.userIds());
    }

    /** Tests that names must not be empty, long, or contain control characters. */
    @Test
    public void testNamesAreChecked() {
        assertEquals("Please enter a name.", lobby.logOn("   ", null, null).refusal());
        assertFalse(lobby.logOn("x".repeat(Lobby.MAX_NAME_LENGTH + 1), null, null).success());
        assertFalse(lobby.logOn("a\nb", null, null).success());
        assertTrue(lobby.logOn("  padded  ", null, null).success());
        assertEquals(List.of("padded"), lobby.userNames());
    }

    /** Tests that a token makes a user the same user again, also while the old log-on is still there. */
    @Test
    public void testTokenIdentifiesTheUser() {
        Lobby.LogOnResult first = logOn("Anna");
        assertNotNull(first.token());

        Lobby.LogOnResult again = lobby.logOn("Somebody else", first.token(), null);
        assertTrue(again.success());
        assertEquals(first.userId(), again.userId(), "The same user.");
        assertEquals(List.of("Anna"), lobby.userNames(), "The server's name stays.");

        Lobby.LogOnResult unknown = lobby.logOn("Anna", "not a token", null);
        assertEquals("That name is already taken.", unknown.refusal());

        lobby.logOff(first.userId());
        Lobby.LogOnResult later = lobby.logOn("Anna", first.token(), null);
        assertTrue(later.userId() != first.userId(), "Without a seat, the user is a new one.");
    }

    /** Tests that a user with a token the server does not know is a new user who keeps that token. */
    @Test
    public void testUnknownTokenIsKept() {
        Lobby.LogOnResult anna = lobby.logOn("Anna", "token of an earlier server", null);

        assertTrue(anna.success(), anna.refusal());
        assertEquals("token of an earlier server", anna.token());
        assertEquals(anna.userId(), lobby.logOn("Anna", anna.token(), null).userId());
    }

    /** Tests that the user who logs on with the host token is the host, and nobody else. */
    @Test
    public void testHost() {
        lobby.setHostToken("secret");
        int anna = logOn("Anna").userId();
        assertFalse(lobby.isHost(anna));
        assertEquals(OptionalInt.empty(), lobby.host());

        int boss = lobby.logOn("Boss", null, "secret").userId();
        assertTrue(lobby.isHost(boss));
        assertFalse(lobby.isHost(anna));
        assertEquals(OptionalInt.of(boss), lobby.host());
    }

    /** Tests that a wrong token, or a token on a server without a host, refuses the log-on. */
    @Test
    public void testWrongHostTokenIsRefused() {
        lobby.setHostToken("secret");
        Lobby.LogOnResult wrong = lobby.logOn("Boss", null, "Secret");
        assertFalse(wrong.success());
        assertEquals("Incorrect host token.", wrong.refusal());
        assertEquals(List.of(), lobby.userNames());

        Lobby withoutHost = new Lobby();
        assertEquals("Incorrect host token.", withoutHost.logOn("Boss", null, "secret").refusal());
    }

    /**
     * Tests that there is one host at a time, that the host may come back after logging off, and
     * that the host replaces their own stale log-on with their token.
     */
    @Test
    public void testOneHostAtATime() {
        lobby.setHostToken("secret");
        Lobby.LogOnResult first = lobby.logOn("One", null, "secret");
        Lobby.LogOnResult second = lobby.logOn("Two", null, "secret");
        assertEquals("A host is already logged on.", second.refusal());
        Lobby.LogOnResult same = lobby.logOn("One", first.token(), "secret");
        assertEquals(first.userId(), same.userId(), "The host's own stale log-on is replaced.");

        lobby.logOff(first.userId());
        assertEquals(OptionalInt.empty(), lobby.host());
        int back = lobby.logOn("One", null, "secret").userId();
        assertEquals(OptionalInt.of(back), lobby.host());
    }

    /** Tests that a new game seats the users who joined in the order they joined, and then open seats. */
    @Test
    public void testNewGameSeatsTheUsersWhoJoined() {
        int anna = logOn("Anna").userId();
        int host = logOn("Host").userId();
        int ben = logOn("Ben").userId();
        lobby.join(host, null);
        lobby.join(anna, null);

        SeatTable seats = lobby.newGameSeats(2, 0);
        assertEquals(List.of("Host", "Anna", "Open seat 1", "Open seat 2"), seats.names());
        lobby.seatNewGame(seats);

        assertEquals(OptionalInt.of(0), lobby.seatOf(host));
        assertEquals(OptionalInt.of(1), lobby.seatOf(anna));
        assertEquals(OptionalInt.empty(), lobby.seatOf(ben), "Ben did not join.");
        assertEquals(OptionalInt.of(anna), lobby.holderOf(1));
        assertEquals(OptionalInt.empty(), lobby.holderOf(2));
        assertEquals(List.of(host, anna), lobby.seatedUserIds());
        assertEquals(new Lobby.Counts(2, 0, 2, 0, 1), lobby.counts());
    }

    /** Tests that nobody can take, release, or be kicked from the seat of a computer player. */
    @Test
    public void testComputerSeatsBelongToTheComputer() {
        int anna = logOn("Anna").userId();
        int ben = logOn("Ben").userId();
        lobby.join(anna, null);
        lobby.seatNewGame(lobby.newGameSeats(0, 2));

        List<Seat> seats = lobby.seats().seats();
        assertEquals(List.of(State.HELD, State.COMPUTER, State.COMPUTER), seats.stream().map(Seat::state).toList());
        String mogul = seats.get(1).playerName();
        assertTrue(Moguls.NAMES.contains(mogul));
        assertEquals(new Lobby.Counts(1, 0, 0, 2, 1), lobby.counts());
        assertEquals(OptionalInt.empty(), lobby.holderOf(1));
        assertEquals(List.of(false, true, true), lobby.seatAccounts().stream().map(PlayerAccount::computer).toList());

        TestUtils.assertThrows(IllegalArgumentException.class, () -> lobby.join(ben, null));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> lobby.join(ben, mogul));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> lobby.release(mogul, false));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> lobby.release(mogul, true));
    }

    /** Tests that computer players avoid the names of users, also of those who do not play. */
    @Test
    public void testComputerPlayersAvoidUserNames() {
        logOn(Moguls.NAMES.getFirst().toUpperCase());

        List<String> names = lobby.newGameSeats(0, Moguls.NAMES.size()).names();

        assertEquals(Moguls.NAMES.size(), names.size());
        assertFalse(names.contains(Moguls.NAMES.getFirst()));
        assertEquals("Computer 1", names.getLast());
    }

    /** Tests that a name of an open seat does not clash with a user's name. */
    @Test
    public void testOpenSeatNamesAvoidUserNames() {
        int user = logOn("open SEAT 1").userId();
        lobby.join(user, null);

        assertEquals(List.of("open SEAT 1", "Open seat 2"), lobby.newGameSeats(1, 0).names());
    }

    /** Tests that the players of the running game play the next new game, too. */
    @Test
    public void testPlayersPlayOn() {
        int anna = logOn("Anna").userId();
        int ben = logOn("Ben").userId();
        lobby.join(anna, null);
        lobby.seatNewGame(lobby.newGameSeats(1, 0));
        lobby.join(ben, null);

        assertEquals(OptionalInt.of(1), lobby.seatOf(ben));
        assertEquals(List.of("Anna", "Ben"), lobby.newGameSeats(0, 0).names());
        TestUtils.assertThrows(IllegalArgumentException.class, () -> lobby.join(logOn("Cleo").userId(), null));
    }

    /**
     * Tests that a seat stays reserved when its user logs off, that only the user's token takes it
     * back, and that the host's release opens it.
     */
    @Test
    public void testSeatStaysReservedForItsUser() {
        Lobby.LogOnResult anna = logOn("Anna");
        int ben = logOn("Ben").userId();
        lobby.join(anna.userId(), null);
        lobby.seatNewGame(lobby.newGameSeats(0, 0));
        lobby.logOff(anna.userId());

        assertEquals(OptionalInt.empty(), lobby.holderOf(0));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> lobby.join(ben, "Anna"));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> lobby.join(ben, null));
        assertEquals(State.RESERVED, lobby.seats().seats().getFirst().state());

        Lobby.LogOnResult back = lobby.logOn("Anna", anna.token(), null);
        assertTrue(back.success());
        assertEquals(OptionalInt.of(0), lobby.seatOf(back.userId()));
        assertEquals(State.HELD, lobby.seats().seats().getFirst().state());

        lobby.logOff(back.userId());
        Lobby.Removal removal = lobby.release("Anna", false);
        assertEquals(OptionalInt.empty(), removal.user(), "Nobody was logged on to lose it.");
        assertTrue(removal.running());
        lobby.join(ben, "Anna");
        assertEquals(OptionalInt.of(0), lobby.seatOf(ben));
        int annaAgain = lobby.logOn("Anna", anna.token(), null).userId();
        assertEquals(OptionalInt.empty(), lobby.seatOf(annaAgain), "The released seat is gone.");
    }

    /** Tests that a kicked user stays barred from the seat after logging on again. */
    @Test
    public void testKickOutlastsTheLogOn() {
        Lobby.LogOnResult anna = logOn("Anna");
        lobby.join(anna.userId(), null);
        lobby.seatNewGame(lobby.newGameSeats(0, 0));
        lobby.release("Anna", true);
        lobby.logOff(anna.userId());

        int again = lobby.logOn("Anna", anna.token(), null).userId();
        TestUtils.assertThrows(IllegalArgumentException.class, () -> lobby.join(again, "Anna"));
    }

    /** Tests that a kick bars the user from the seat, and a release does not. */
    @Test
    public void testKickBarsTheUser() {
        int anna = logOn("Anna").userId();
        lobby.join(anna, null);
        lobby.seatNewGame(lobby.newGameSeats(1, 0));

        Lobby.Removal removal = lobby.release("Anna", true);
        assertEquals(OptionalInt.of(anna), removal.user());
        assertEquals(OptionalInt.empty(), lobby.seatOf(anna));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> lobby.join(anna, "Anna"));
        lobby.join(anna, null);
        assertEquals(OptionalInt.of(1), lobby.seatOf(anna), "The first open seat that is not barred.");

        lobby.leave(anna);
        lobby.release("Open seat 1", false);
        lobby.join(anna, "Open seat 1");
        assertEquals(OptionalInt.of(1), lobby.seatOf(anna));
    }

    /** Tests that a user holds one seat, which only leaving gives up in the running game. */
    @Test
    public void testOneSeatPerUser() {
        int anna = logOn("Anna").userId();
        lobby.join(anna, null);
        lobby.seatNewGame(lobby.newGameSeats(1, 0));

        TestUtils.assertThrows(IllegalArgumentException.class, () -> lobby.join(anna, "Open seat 1"));
        lobby.join(anna, "Anna");
        assertEquals(OptionalInt.of(0), lobby.seatOf(anna));

        lobby.leave(anna);
        assertEquals(OptionalInt.empty(), lobby.seatOf(anna));
        assertEquals(OptionalInt.empty(), lobby.holderOf(0));
        lobby.join(anna, "Open seat 1");
        assertEquals(OptionalInt.of(1), lobby.seatOf(anna));
    }

    /** Tests that a rename changes the user and the player, and refuses names that are in use. */
    @Test
    public void testRename() {
        int anna = logOn("Anna").userId();
        int ben = logOn("Ben").userId();
        lobby.join(anna, null);
        lobby.seatNewGame(lobby.newGameSeats(1, 0));

        Lobby.Renamed renamed = lobby.rename(anna, "Annabel");
        assertEquals("Annabel", renamed.name());
        assertEquals(OptionalInt.of(0), renamed.seat());
        assertEquals(List.of("Annabel"), lobby.seatNames().subList(0, 1));
        assertEquals("Annabel", lobby.name(anna));

        assertEquals(OptionalInt.empty(), lobby.rename(ben, "Benjamin").seat(), "Ben has no seat.");
        TestUtils.assertThrows(IllegalArgumentException.class, () -> lobby.rename(ben, "annabel"));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> lobby.rename(anna, "Open seat 1"));
        assertEquals("ANNABEL", lobby.rename(anna, "ANNABEL").name(), "A change of case is a rename, too.");
    }

    /** Tests that a prepared saved game shows its seats, and that the users take them before it is loaded. */
    @Test
    public void testPreparedGame() {
        Lobby.LogOnResult anna = logOn("Anna");
        int ben = logOn("Ben").userId();
        List<PlayerAccount> accounts = List.of(new PlayerAccount("Xena", Lobby.hash(anna.token())),
                new PlayerAccount("Yuri"), new PlayerAccount("Zed"));

        lobby.prepare("saved", accounts);
        SetSeatsCommandToClient shown = lobby.seats();
        assertEquals(Phase.PREPARED, shown.phase());
        assertEquals("saved", shown.savedGame());
        assertEquals(new Seat("Xena", "Anna", State.HELD), shown.seats().get(0));
        assertEquals(new Seat("Yuri", null, State.OPEN), shown.seats().get(1));
        assertTrue(lobby.isPrepared("saved"));

        lobby.join(ben, "Yuri");
        lobby.join(ben, "Zed");
        assertEquals(State.OPEN, lobby.seats().seats().get(1).state(), "In a prepared game a user changes the seat.");
        assertFalse(lobby.isGameRunning());

        lobby.seatLoaded(accounts, true);
        assertTrue(lobby.isGameRunning());
        assertFalse(lobby.hasPrepared());
        assertEquals(OptionalInt.of(0), lobby.seatOf(anna.userId()));
        assertEquals(OptionalInt.of(2), lobby.seatOf(ben));
        assertEquals(List.of("Xena", "Yuri", "Zed"), lobby.seatNames());
    }

    /** Tests that a loaded game that was not prepared gives seats only to the users it remembers. */
    @Test
    public void testLoadedGameWithoutPreparation() {
        Lobby.LogOnResult anna = logOn("Anna");
        int ben = logOn("Ben").userId();

        lobby.seatLoaded(List.of(new PlayerAccount("Xena", Lobby.hash(anna.token())), new PlayerAccount("Yuri")),
                false);

        assertEquals(OptionalInt.of(0), lobby.seatOf(anna.userId()));
        assertEquals(OptionalInt.empty(), lobby.seatOf(ben));
        assertEquals(List.of(new PlayerAccount("Xena", Lobby.hash(anna.token())), new PlayerAccount("Yuri")),
                lobby.seatAccounts());
        assertEquals(new Lobby.Counts(1, 0, 1, 0, 1), lobby.counts());
    }

    /** Tests the seats shown before any game: the users who joined. */
    @Test
    public void testRosterIsShownBeforeAGame() {
        int anna = logOn("Anna").userId();
        lobby.join(anna, null);

        SetSeatsCommandToClient shown = lobby.seats();
        assertEquals(Phase.ROSTER, shown.phase());
        assertEquals(List.of(new Seat("Anna", "Anna", State.HELD)), shown.seats());
        TestUtils.assertThrows(IllegalArgumentException.class, () -> lobby.join(anna, "Anna"));

        lobby.leave(anna);
        assertEquals(List.of(), lobby.seats().seats());
        lobby.join(anna, null);
        lobby.logOff(anna);
        assertEquals(List.of(), lobby.seats().seats(), "A user who logs off drops off the list.");
    }
}
