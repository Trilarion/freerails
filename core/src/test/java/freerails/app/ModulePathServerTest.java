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
import freerails.network.LogOnRequest;
import freerails.network.LogOnResponse;
import freerails.network.NetworkLimits;
import freerails.network.message.JoinGameCommandToServer;
import freerails.network.message.LoadGameCommandToServer;
import freerails.network.message.NewGameCommandToServer;
import freerails.network.message.SaveGameCommandToServer;
import freerails.network.message.SetWorldCommandToClient;
import freerails.util.net.Connection;
import org.junit.jupiter.api.Test;


import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Starts the headless server as the module {@code freerails.core} on the module path, as
 * {@code distZip} and {@code jpackage} run it, and plays through the protocol. The other tests run
 * on the class path, where the encapsulation of modules does not apply, so only this test finds a
 * resource or a reflective access that the module blocks.
 */
public class ModulePathServerTest {

    private static final Pattern PORT = Pattern.compile("listening on port (\\d+)");

    /**
     * Tests that the server starts as a module, loads each scenario from its resources (which reads
     * JSON with Gson), and sends the world to the host.
     * @throws Exception if the process or the connection fails
     */
    @Test
    public void testServerRunsAsAModule() throws Exception {
        String modulePath = System.getProperty("freerails.modulePath");
        assertNotNull(modulePath, "The build passes the module path.");
        Path home = Files.createTempDirectory("module-server");
        Process process = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "--module-path", modulePath,
                "--module", "freerails.core/freerails.app.ServerMain",
                "--port", "0", "--local-only", "--data-folder", home.toString())
                .redirectErrorStream(true)
                .start();
        Connection connection = null;
        try {
            int port = awaitPort(process);
            Optional<RunningServerFile.Content> running =
                    RunningServerFile.read(home);
            assertTrue(running.isPresent(), "The server wrote the file about itself.");
            assertEquals(port, running.get().port());
            assertFalse(running.get().insideApplication());

            connection = Connection.make(new InetSocketAddress(InetAddress.getLoopbackAddress(), port),
                    NetworkLimits.MESSAGE_FILTER);
            connection.sendObject(new LogOnRequest("Host", null, running.get().hostToken()));
            LogOnResponse response = (LogOnResponse) connection.receiveObject();
            assertTrue(response.success(), response.message());
            assertTrue(response.host());

            connection.sendObject(new JoinGameCommandToServer(null));
            for (String scenario : new ClasspathScenarioSource().names()) {
                connection.sendObject(new NewGameCommandToServer(scenario));
                String received = awaitWorld(connection);
                assertNull(received, "The host receives the world of " + scenario + ", but got: " + received);
            }
            // Gson has to be allowed to read the records of the game files.
            connection.sendObject(new SaveGameCommandToServer("saved"));
            connection.sendObject(new LoadGameCommandToServer("saved"));
            String received = awaitWorld(connection);
            assertNull(received, "The host receives the world of the saved game, but got: " + received);
            connection.close();
            connection = null;

            // The same user stops the server with --stop, which reads that file.
            Process stop = new ProcessBuilder(
                    Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                        "--module-path", modulePath,
                    "--module", "freerails.core/freerails.app.ServerMain",
                    "--stop", "--data-folder", home.toString())
                    .redirectErrorStream(true)
                    .start();
            String stopOutput = new String(stop.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(stop.waitFor(30, TimeUnit.SECONDS), "--stop did not end.");
            assertEquals(0, stop.exitValue(), stopOutput);
            assertTrue(process.waitFor(30, TimeUnit.SECONDS), "The server ends after the shutdown.");
            assertEquals(0, process.exitValue());
            assertFalse(RunningServerFile.read(home).isPresent(), "The shutdown removed the file.");
            // The log is closed only after the last entry.
            String log = Files.readString(home.resolve("freerails.log"));
            assertTrue(log.contains("Server stopped."), log);
            String lastOutput = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertFalse(lastOutput.contains("LOGGER ERROR"), lastOutput);
        } finally {
            if (connection != null) {
                connection.close();
            }
            process.destroy();
            process.waitFor(10, TimeUnit.SECONDS);
            process.destroyForcibly();
        }
    }

    /**
     * Reads the output of the server until it tells its port.
     *
     * @param process the server process
     * @return the port
     * @throws IOException if the output cannot be read or ends first
     */
    private static int awaitPort(Process process) throws IOException {
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder output = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            output.append(line).append('\n');
            Matcher matcher = PORT.matcher(line);
            if (matcher.find()) {
                return Integer.parseInt(matcher.group(1));
            }
        }
        throw new IOException("The server ended before it listened:\n" + output);
    }

    /**
     * Waits for the world to arrive.
     *
     * @param connection the connection of the host
     * @return null if the world arrived in time, otherwise the messages received instead
     */
    private static String awaitWorld(Connection connection) {
        StringBuilder received = new StringBuilder();
        long deadline = System.currentTimeMillis() + 20_000;
        while (System.currentTimeMillis() < deadline) {
            Optional<java.io.Serializable> message = connection.receiveObject(Duration.ofSeconds(1));
            if (message.isPresent()) {
                if (message.get() instanceof SetWorldCommandToClient) {
                    return null;
                }
                received.append(message.get()).append('\n');
            }
        }
        return received.toString();
    }
}
