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

import freerails.io.scenario.ClasspathScenarioSource;
import freerails.server.InMemorySavedGameStore;
import junit.framework.TestCase;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Tests the runner of a server.
 */
public class ServerRunnerTest extends TestCase {

    /** Keeps a server local unless it is opened to the network. */
    public void testSelectsBindAddressFromTheOpenSetting() {
        InetSocketAddress closed = ServerRunner.socketAddress(false, 0);
        InetSocketAddress open = ServerRunner.socketAddress(true, 0);

        assertTrue(closed.getAddress().isLoopbackAddress());
        assertTrue(open.getAddress().isAnyLocalAddress());
    }

    /**
     * Tests that a started server has a host token in a file, which goes when it stops, and that
     * the token is not printed.
     * @throws IOException if the temporary folder fails
     */
    public void testStartWritesAndStopRemovesTheTokenFile() throws IOException {
        Path folder = Files.createTempDirectory("runner");
        ServerRunner runner = new ServerRunner(new ClasspathScenarioSource(), new InMemorySavedGameStore(), folder);
        try {
            ServerRunner.Started started = runner.start(0, false);
            assertTrue(started.port() > 0);
            Path file = HostTokenFile.fileFor(folder, started.port());
            assertTrue(Files.exists(file));
            assertFalse(started.toString().contains(started.hostToken()));

            runner.stop();
            assertFalse(Files.exists(file));
        } finally {
            runner.stop();
            try (var files = Files.list(folder)) {
                files.forEach(file -> file.toFile().delete());
            }
            Files.deleteIfExists(folder);
        }
    }
}
