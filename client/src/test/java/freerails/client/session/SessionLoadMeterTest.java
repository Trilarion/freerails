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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests when the client pings the server and which round trip it shows.
 */
public class SessionLoadMeterTest {

    private static final long MILLI = 1_000_000L;

    private final SessionLoadMeter meter = new SessionLoadMeter();

    /** Tests that pings are apart, and that none is sent while one is unanswered. */
    @Test
    public void testPingsNowAndThen() {
        assertTrue(meter.pingDue(0));
        assertFalse(meter.pingDue(5000 * MILLI), "unanswered");
        meter.pongReceived(0, 5000 * MILLI);
        assertTrue(meter.pingDue(5000 * MILLI));
        meter.pongReceived(5000 * MILLI, 5040 * MILLI);
        assertFalse(meter.pingDue(6999 * MILLI), "too soon");
        assertTrue(meter.pingDue(7000 * MILLI));
    }

    /** Tests that a long wait for an answer shows before the answer arrives. */
    @Test
    public void testRoundTripGrowsWithoutAnswer() {
        assertTrue(meter.load(0).roundTripMillis().isEmpty());
        meter.pingDue(0);
        meter.pongReceived(0, 40 * MILLI);
        assertEquals(40, meter.load(50 * MILLI).roundTripMillis().getAsDouble(), 1e-9);

        meter.pingDue(2000 * MILLI);
        assertEquals(40, meter.load(2010 * MILLI).roundTripMillis().getAsDouble(), 1e-9);
        assertEquals(900, meter.load(2900 * MILLI).roundTripMillis().getAsDouble(), 1e-9);
    }

    /** Tests the wait and the number of messages. */
    @Test
    public void testLag() {
        meter.received(2, 0);
        meter.applied(10, 0);
        meter.applied(30, 0);

        assertEquals(20, meter.load(0).lagMillis().average(), 1e-9);
        assertEquals(30, meter.load(0).lagMillis().maximum(), 0);
        assertEquals(2, meter.load(0).waitingMessages().maximum(), 0);
    }
}
