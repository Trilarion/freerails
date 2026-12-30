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

import freerails.network.NetworkLimits;
import junit.framework.TestCase;

import java.nio.file.Path;

/**
 * Tests the command line of the headless server.
 */
public class ServerMainTest extends TestCase {

    /** Tests that the server is open to the network on the default port unless told otherwise. */
    public void testDefaults() {
        ServerMain.Options options = ServerMain.parse(new String[0]);

        assertEquals(NetworkLimits.DEFAULT_PORT, options.port());
        assertTrue(options.openToNetwork());
    }

    /** Tests that the port and the local-only option are read. */
    public void testPortAndLocalOnly() {
        ServerMain.Options options = ServerMain.parse(new String[] {"--port", "1234", "--local-only"});

        assertEquals(1234, options.port());
        assertFalse(options.openToNetwork());
        assertEquals("Zero chooses a free port.", 0, ServerMain.parse(new String[] {"--port", "0"}).port());
    }

    /** Tests that the stop option takes no other option, as the running server is known. */
    public void testStop() {
        assertTrue(ServerMain.parse(new String[] {"--stop"}).stop());
        assertFalse(ServerMain.parse(new String[0]).stop());
        for (String[] args : new String[][] {{"--stop", "--local-only"}, {"--stop", "--port", "1234"},
                {"--stop", "--debug"}}) {
            try {
                ServerMain.parse(args);
                fail("Accepted " + String.join(" ", args));
            } catch (IllegalArgumentException expected) {
                assertEquals(ServerMain.usage(), expected.getMessage());
            }
        }
    }

    /** Tests that debug messages are only logged if the user asks for them. */
    public void testDebug() {
        assertFalse(ServerMain.parse(new String[0]).debug());
        assertTrue(ServerMain.parse(new String[] {"--debug", "--port", "1234"}).debug());
    }

    /** Tests that all files go to another folder if the user chooses one, also to stop the server there. */
    public void testDataFolder() {
        assertNull(ServerMain.parse(new String[0]).dataFolder());
        assertEquals(Path.of("data").toAbsolutePath(),
                ServerMain.parse(new String[] {"--data-folder", "data"}).dataFolder());
        ServerMain.Options stop = ServerMain.parse(new String[] {"--stop", "--data-folder", "data"});
        assertTrue(stop.stop());
        assertEquals(Path.of("data").toAbsolutePath(), stop.dataFolder());
    }

    /** Tests that unknown options and bad ports are refused with the usage. */
    public void testRefusesWrongArguments() {
        for (String[] args : new String[][] {{"--client"}, {"--port"}, {"--port", "x"}, {"--port", "70000"},
                {"--port", "-1"}, {"--data-folder"}, {"--data-folder", "--stop"}}) {
            try {
                ServerMain.parse(args);
                fail("Accepted " + String.join(" ", args));
            } catch (IllegalArgumentException expected) {
                assertEquals(ServerMain.usage(), expected.getMessage());
            }
        }
    }
}
