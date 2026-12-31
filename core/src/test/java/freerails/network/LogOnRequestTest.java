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

package freerails.network;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link LogOnRequest}.
 */
public class LogOnRequestTest {

    /** Tests that the request prints the user name only, so that no secret reaches a log. */
    @Test
    public void testToStringHidesTheSecrets() {
        LogOnRequest request = new LogOnRequest("Anna", "my password", "my token");

        assertEquals("Anna", request.toString());
    }

    /** Tests that an ordinary user presents no host token. */
    @Test
    public void testOrdinaryUserHasNoToken() {
        assertNull(new LogOnRequest("Anna", "password").hostToken());
    }

    /** Tests that requests and answers have the version of the protocol, which is never that of old programs. */
    @Test
    public void testHasTheProtocolVersion() {
        assertTrue(NetworkLimits.PROTOCOL_VERSION > 0);
        assertEquals(NetworkLimits.PROTOCOL_VERSION, new LogOnRequest("Anna").protocolVersion());
        assertEquals(NetworkLimits.PROTOCOL_VERSION, LogOnResponse.success(false, "token").protocolVersion());
        assertEquals(NetworkLimits.PROTOCOL_VERSION, LogOnResponse.failure("No.").protocolVersion());
    }
}
