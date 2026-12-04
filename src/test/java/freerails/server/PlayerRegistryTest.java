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

/**
 * Tests the log-on rules and the account replacement of {@link PlayerRegistry}.
 */
public class PlayerRegistryTest extends TestCase {

    private static final PlayerAccount FIRST = new PlayerAccount("Name", "password");
    private static final PlayerAccount SECOND = new PlayerAccount("Name2", "password2");

    private PlayerRegistry registry;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        registry = new PlayerRegistry();
    }

    /**
     * Tests that new players get consecutive ids and an account.
     */
    public void testNewPlayersGetTheNextId() {
        assertEquals(0, registry.logOn(FIRST, true).id());
        assertEquals(1, registry.logOn(SECOND, true).id());
        assertEquals(List.of(new PlayerAccount("Name", "password"), new PlayerAccount("Name2", "password2")),
                registry.accounts());
        assertEquals(List.of("Name", "Name2"), registry.loggedOnNames());
    }

    /**
     * Tests that a player who is logged on cannot log on a second time.
     */
    public void testAlreadyLoggedOn() {
        assertTrue(registry.logOn(FIRST, true).success());
        PlayerRegistry.LogOnResult response = registry.logOn(FIRST, true);
        assertFalse(response.success());
        assertEquals("Already logged on.", response.refusal());
    }

    /**
     * Tests that usernames that differ only in case belong to the same player, as player names in
     * the game world do.
     */
    public void testUsernamesIgnoreCase() {
        assertTrue(registry.logOn(new PlayerAccount("Name", "password"), true).success());
        PlayerRegistry.LogOnResult response = registry.logOn(new PlayerAccount("NAME", "other"), true);
        assertFalse("The account of Name is used, with its password.", response.success());
        assertEquals("Incorrect password.", response.refusal());
        assertEquals(List.of("Name"), registry.names());
    }

    /**
     * Tests that new players are refused when they are not allowed, while registered players get in.
     */
    public void testNewPlayersNotAllowed() {
        assertTrue(registry.logOn(FIRST, true).success());
        registry.logOff(0);

        assertFalse(registry.logOn(SECOND, false).success());
        assertEquals(List.of("Name"), registry.names());
        PlayerRegistry.LogOnResult response = registry.logOn(FIRST, false);
        assertTrue(response.success());
        assertEquals(0, response.id());
    }

    /**
     * Tests that a player who logged off logs on again under the same id, but only with the right password.
     */
    public void testLogOffAndOnAgain() {
        registry.logOn(FIRST, true);
        registry.logOn(SECOND, true);

        assertTrue(registry.logOff(0));
        assertFalse("Logging off twice changes nothing.", registry.logOff(0));
        assertFalse(registry.isLoggedOn(0));
        assertEquals("A logged-off player stays registered.", List.of("Name", "Name2"), registry.names());
        assertEquals(List.of("Name2"), registry.loggedOnNames());

        assertFalse("Wrong password.", registry.logOn(new PlayerAccount("Name", "batman"), true).success());
        assertFalse(registry.isLoggedOn(0));
        assertEquals(0, registry.logOn(FIRST, true).id());
        assertTrue(registry.isLoggedOn(0));
    }

    /**
     * Tests that replacing the accounts keeps logged-on participants under their new id and logs off
     * everyone else, including a player whose password differs.
     */
    public void testReplaceAccounts() {
        registry.logOn(new PlayerAccount("Other", "other"), true); // 0
        registry.logOn(SECOND, true);                              // 1
        registry.logOn(new PlayerAccount("Changed", "old"), true); // 2
        registry.logOn(new PlayerAccount("Idle", "idle"), true);   // 3
        registry.logOff(3);

        Map<Integer, Integer> newIds = registry.replaceAccounts(List.of(
                new PlayerAccount("Name", "password"),
                new PlayerAccount("Name2", "password2"),
                new PlayerAccount("Changed", "new"),
                new PlayerAccount("Idle", "idle")));

        assertEquals(Map.of(1, 1), newIds);
        assertEquals(List.of("Name", "Name2", "Changed", "Idle"), registry.names());
        assertEquals(List.of("Name2"), registry.loggedOnNames());
        assertFalse("Name2 is still logged on.", registry.logOn(SECOND, false).success());
        assertEquals(0, registry.logOn(FIRST, false).id());
        assertFalse("The saved password counts.", registry.logOn(new PlayerAccount("Changed", "old"), false).success());
        assertFalse("New players are not allowed.", registry.logOn(new PlayerAccount("Other", "other"), false).success());
    }

    /**
     * Tests that a participant moves to the id the loaded game gives them.
     */
    public void testReplaceAccountsMovesIds() {
        registry.logOn(SECOND, true);

        assertEquals(Map.of(0, 1), registry.replaceAccounts(List.of(
                new PlayerAccount("Name", "password"), new PlayerAccount("Name2", "password2"))));
        assertTrue(registry.isLoggedOn(1));
        assertFalse(registry.isLoggedOn(0));
    }
}
