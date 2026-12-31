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

import freerails.network.message.SetServerStatsCommandToClient.Load;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the figures about the load of the server and when it warns.
 */
public class ServerLoadTest {

    private static final long MILLI = 1_000_000L;
    private static final long SECOND = 1000 * MILLI;

    private final ServerLoad load = new ServerLoad();

    /** Tests the averages and the largest values. */
    @Test
    public void testFigures() {
        assertEquals(Load.NONE, load.load(0));

        load.moveAnswered(20, SECOND);
        load.moveAnswered(40, SECOND);
        assertFalse(load.updated(2, SECOND, 10, SECOND + 4 * MILLI));
        assertFalse(load.updated(0, SECOND, 48, SECOND + 8 * MILLI));

        assertEquals(new Load(1, 2, 2, 30, 40, 6, 8, 48), load.load(SECOND + 8 * MILLI));
    }

    /** Tests that a server that cannot keep up is reported at most once a minute. */
    @Test
    public void testWarnsOncePerMinute() {
        assertFalse(load.updated(0, 0, ServerLoad.WARNING_MILLIS, 0));
        assertTrue(load.updated(0, 0, ServerLoad.WARNING_MILLIS + 1, 0));
        assertFalse(load.updated(0, 0, 5000, 59 * SECOND));
        assertTrue(load.updated(0, 0, 5000, 60 * SECOND));
    }
}
