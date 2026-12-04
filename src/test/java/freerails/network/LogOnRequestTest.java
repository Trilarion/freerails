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

import junit.framework.TestCase;

/**
 * Tests the log-on request.
 */
public class LogOnRequestTest extends TestCase {

    /**
     * Tests string representation omits password behavior.
     */
    public void testStringRepresentationOmitsPassword() {
        LogOnRequest request = new LogOnRequest("player", "secret");

        assertEquals("player", request.toString());
        assertFalse(request.toString().contains("secret"));
        assertEquals(request, new LogOnRequest("player", "secret"));
        assertFalse(request.equals(new LogOnRequest("player", "different")));
    }
}
