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

import freerails.server.storage.PlayerAccount;
import junit.framework.TestCase;

import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/**
 * Tests the {@link Lobby}: log-ons, the host, and the seats of new and loaded games.
 */
public class LobbyTest extends TestCase {

    private Lobby lobby;

    /**
     * Creates an empty lobby.
     *
     * @throws Exception if the set up fails
     */
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        lobby = new Lobby();
    }

    /** Tests that user ids follow the log-ons and that a name logs on only once, ignoring case. */
    public void testLogOn() {
        assertEquals(0, lobby.logOn(new PlayerAccount("Anna", "a")).userId());
        assertEquals(1, lobby.logOn(new PlayerAccount("Ben", "b")).userId());
        Lobby.LogOnResult again = lobby.logOn(new PlayerAccount("anna", "a"));
        assertFalse(again.success());
        assertEquals("Already logged on.", again.refusal());
        assertEquals(List.of("Anna", "Ben"), lobby.userNames());

        assertTrue(lobby.logOff(0));
        assertFalse(lobby.logOff(0));
        assertEquals("Ids are not reused.", 2, lobby.logOn(new PlayerAccount("Anna", "a")).userId());
        assertEquals(List.of(1, 2), lobby.userIds());
    }

    /** Tests that the user who logs on with the host token is the host, and nobody else. */
    public void testHost() {
        lobby.setHostToken("secret");
        int anna = lobby.logOn(new PlayerAccount("Anna", "a")).userId();
        assertFalse(lobby.isHost(anna));
        assertEquals(OptionalInt.empty(), lobby.host());

        int boss = lobby.logOn(new PlayerAccount("Boss", "b"), "secret").userId();
        assertTrue(lobby.isHost(boss));
        assertFalse(lobby.isHost(anna));
        assertEquals(OptionalInt.of(boss), lobby.host());
    }

    /** Tests that a wrong token, or a token on a server without a host, refuses the log-on. */
    public void testWrongHostTokenIsRefused() {
        lobby.setHostToken("secret");
        Lobby.LogOnResult wrong = lobby.logOn(new PlayerAccount("Boss", "b"), "Secret");
        assertFalse(wrong.success());
        assertEquals("Incorrect host token.", wrong.refusal());
        assertEquals(List.of(), lobby.userNames());

        Lobby withoutHost = new Lobby();
        assertEquals("Incorrect host token.", withoutHost.logOn(new PlayerAccount("Boss", "b"), "secret").refusal());
    }

    /** Tests that there is one host at a time, and that the host may come back after logging off. */
    public void testOneHostAtATime() {
        lobby.setHostToken("secret");
        int first = lobby.logOn(new PlayerAccount("One", "1"), "secret").userId();
        Lobby.LogOnResult second = lobby.logOn(new PlayerAccount("Two", "2"), "secret");
        assertEquals("A host is already logged on.", second.refusal());

        lobby.logOff(first);
        assertEquals(OptionalInt.empty(), lobby.host());
        int back = lobby.logOn(new PlayerAccount("One", "1"), "secret").userId();
        assertEquals(OptionalInt.of(back), lobby.host());
    }

    /** Tests that a new game seats the host first, then the others in log-on order. */
    public void testSeatEveryone() {
        lobby.setHostToken("secret");
        int anna = lobby.logOn(new PlayerAccount("Anna", "a")).userId();
        int host = lobby.logOn(new PlayerAccount("Host", "h"), "secret").userId();
        int ben = lobby.logOn(new PlayerAccount("Ben", "b")).userId();

        assertEquals(List.of("Host", "Anna", "Ben"), lobby.seatEveryone());

        assertEquals(OptionalInt.of(0), lobby.seatOf(host));
        assertEquals(OptionalInt.of(1), lobby.seatOf(anna));
        assertEquals(OptionalInt.of(2), lobby.seatOf(ben));
        assertEquals(OptionalInt.of(anna), lobby.holderOf(1));
        assertEquals(List.of(host, anna, ben), lobby.seatedUserIds());
    }

    /** Tests that a seat becomes free on log-off and is taken again only with its password. */
    public void testFreeSeatNeedsItsPassword() {
        int anna = lobby.logOn(new PlayerAccount("Anna", "a")).userId();
        lobby.seatEveryone();
        lobby.logOff(anna);
        assertEquals(OptionalInt.empty(), lobby.holderOf(0));

        Lobby.LogOnResult wrong = lobby.logOn(new PlayerAccount("Anna", "x"));
        assertEquals("Incorrect password.", wrong.refusal());
        int back = lobby.logOn(new PlayerAccount("ANNA", "a")).userId();
        assertEquals(OptionalInt.of(0), lobby.seatOf(back));

        int ben = lobby.logOn(new PlayerAccount("Ben", "b")).userId();
        assertEquals("A user without a player stays seatless.", OptionalInt.empty(), lobby.seatOf(ben));
        assertEquals(List.of("Anna"), lobby.seatNames());
    }

    /**
     * Tests that a loaded game seats the claimers first, then users by name and password, and
     * ignores claims of users who logged off.
     */
    public void testSeatLoaded() {
        int anna = lobby.logOn(new PlayerAccount("Anna", "a")).userId();
        int ben = lobby.logOn(new PlayerAccount("Ben", "b")).userId();
        int cleo = lobby.logOn(new PlayerAccount("Cleo", "c")).userId();
        int gone = lobby.logOn(new PlayerAccount("Gone", "g")).userId();
        lobby.logOff(gone);
        List<PlayerAccount> accounts = List.of(new PlayerAccount("Xena", "a"), new PlayerAccount("Ben", "b"),
                new PlayerAccount("Cleo", "wrong"), new PlayerAccount("Yuri", "y"));

        lobby.seatLoaded(accounts, Map.of(0, anna, 3, gone));

        assertEquals(OptionalInt.of(0), lobby.seatOf(anna));
        assertEquals(OptionalInt.of(1), lobby.seatOf(ben));
        assertEquals("The password does not match.", OptionalInt.empty(), lobby.seatOf(cleo));
        assertEquals(OptionalInt.empty(), lobby.holderOf(3));
        assertEquals(List.of("Xena", "Ben", "Cleo", "Yuri"), lobby.seatNames());
    }
}
