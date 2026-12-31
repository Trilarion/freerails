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

package freerails.server.storage;

import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Tests the player account.
 */
public class PlayerAccountTest {

    /**
     * Tests that the string representation omits the token hash and that accounts compare by value.
     */
    @Test
    public void testStringRepresentationOmitsPassword() {
        PlayerAccount account = new PlayerAccount("player", "hash");

        assertEquals("player", account.toString());
        assertFalse(account.toString().contains("hash"));
        assertEquals(new PlayerAccount("player", "hash"), account);
        assertFalse(account.equals(new PlayerAccount("player", "different")));
    }

    /**
     * Tests that an account needs a username; the token hash is optional.
     */
    @Test
    public void testRejectsMissingValues() {
        TestUtils.assertThrows(NullPointerException.class, () -> new PlayerAccount(null, "hash"));
        TestUtils.assertThrows(NullPointerException.class, () -> new PlayerAccount(null));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> new PlayerAccount("player", "hash", true));
    }
}
