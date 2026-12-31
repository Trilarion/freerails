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

package freerails.app;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the first entry of the log. */
public class ApplicationLogTest {

    /** It names the program and the system, but not the user. */
    @Test
    public void testFirstEntry() {
        String entry = ApplicationLog.firstEntry();
        for (String part : new String[] {Version.VERSION, Version.GIT_REVISION, System.getProperty("java.version"),
                System.getProperty("os.name"), System.getProperty("os.arch")}) {
            assertTrue(entry.contains(part), entry + " lacks " + part);
        }
        assertFalse(entry.contains(System.getProperty("user.home")));
    }
}
