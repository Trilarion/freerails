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

import freerails.server.InMemoryGameStore;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests the runner of a server.
 */
public class ServerRunnerTest {

    /** Keeps a server local unless it is opened to the network. */
    @Test
    public void testSelectsBindAddressFromTheOpenSetting() {
        InetSocketAddress closed = ServerRunner.socketAddress(false, 0);
        InetSocketAddress open = ServerRunner.socketAddress(true, 0);

        assertTrue(closed.getAddress().isLoopbackAddress());
        assertTrue(open.getAddress().isAnyLocalAddress());
    }

    /**
     * Tests that a started server is described in a file, which goes when it stops, and that the
     * token is not printed.
     * @throws IOException if the temporary folder fails
     */
    @Test
    public void testStartWritesAndStopRemovesTheFile() throws IOException {
        Path folder = Files.createTempDirectory("runner");
        ServerRunner runner = new ServerRunner(new InMemoryGameStore(), folder, true);
        try {
            ServerRunner.Started started = runner.start(0, false);
            assertTrue(started.port() > 0);
            assertEquals(Optional.of(new RunningServerFile.Content(started.port(), started.hostToken(), true)),
                    RunningServerFile.read(folder));
            assertFalse(started.toString().contains(started.hostToken()));

            runner.stop();
            assertFalse(Files.exists(RunningServerFile.fileIn(folder)));
        } finally {
            runner.stop();
            try (var files = Files.list(folder)) {
                files.forEach(file -> file.toFile().delete());
            }
            Files.deleteIfExists(folder);
        }
    }

    /**
     * Tests that no server can be started once the runner is closed, while a stopped one can be
     * started again.
     * @throws IOException if the temporary folder fails
     */
    @Test
    public void testNoServerStartsAfterClose() throws IOException {
        Path folder = Files.createTempDirectory("runner");
        try (ServerRunner runner = new ServerRunner(new InMemoryGameStore(), folder, true)) {
            runner.start(0, false);
            runner.stop();
            runner.start(0, false);
            runner.close();
            assertFalse(Files.exists(RunningServerFile.fileIn(folder)));
            try {
                runner.start(0, false);
                fail("A closed runner must not start a server.");
            } catch (IllegalStateException expected) {
                // expected
            }
            assertFalse(Files.exists(RunningServerFile.fileIn(folder)));
        } finally {
            Files.deleteIfExists(folder);
        }
    }

    /**
     * Tests that whoever takes the server lock removes the file a crashed server left, and that the
     * file stays when the lock is taken.
     * @throws IOException if the temporary folder fails
     */
    @Test
    public void testTakingTheLockRemovesALeftoverFile() throws IOException {
        Path folder = Files.createTempDirectory("lock");
        Path lockFile = folder.resolve("server.lock");
        RunningServerFile.Content content = new RunningServerFile.Content(1234, "token", false);
        try {
            RunningServerFile.write(folder, content);
            try (InstanceLock lock = ServerRunner.tryAcquireServerLock(lockFile).orElseThrow()) {
                assertNotNull(lock);
                assertEquals(Optional.empty(), RunningServerFile.read(folder));

                RunningServerFile.write(folder, content);
                assertFalse(ServerRunner.tryAcquireServerLock(lockFile).isPresent());
                assertEquals(Optional.of(content), RunningServerFile.read(folder));
            }
        } finally {
            RunningServerFile.delete(folder);
            Files.deleteIfExists(lockFile);
            Files.deleteIfExists(folder);
        }
    }
}
