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

import freerails.server.GameServer;
import freerails.server.ServerHost;
import freerails.server.simulation.StandardSimulation;
import freerails.server.storage.SavedGameStore;
import freerails.server.storage.ScenarioSource;
import org.tinylog.Logger;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/**
 * Runs a game server: it creates the {@link GameServer} with a new host token, starts its
 * updates, lets clients connect, and writes the host token to a file for other processes of the
 * user (see {@link HostTokenFile}). Both the desktop application, for the server it embeds, and
 * the headless {@link ServerMain} use it, so a server behaves the same wherever it runs.
 */
public final class ServerRunner {

    /**
     * What a started server tells its owner.
     *
     * @param port the port the server listens on
     * @param hostToken the secret that makes a user the server's host
     */
    public record Started(int port, String hostToken) {

        /**
         * Prints the port only, so that the token does not reach a log.
         *
         * @return the text
         */
        @Override
        public String toString() {
            return "Started[port=" + port + ']';
        }
    }

    private final ScenarioSource scenarios;
    private final SavedGameStore saveGames;
    private final Path tokenFolder;
    private volatile Runnable shutdownHandler;
    private ServerHost host;
    private int tokenPort = -1;

    /**
     * Creates the runner, which does nothing until it is started.
     *
     * @param scenarios the scenario source used by the server
     * @param saveGames the saved-game store used by the server
     * @param tokenFolder the folder the host token file goes to
     */
    public ServerRunner(ScenarioSource scenarios, SavedGameStore saveGames, Path tokenFolder) {
        this.scenarios = Objects.requireNonNull(scenarios, "scenarios");
        this.saveGames = Objects.requireNonNull(saveGames, "saveGames");
        this.tokenFolder = Objects.requireNonNull(tokenFolder, "tokenFolder");
    }

    /**
     * Says what happens when the host of the server asks it to shut down. Without a handler the
     * server refuses, because whoever embeds it owns it.
     *
     * @param handler what to do, which only signals the owner of the runner, or null
     */
    public void setShutdownHandler(Runnable handler) {
        this.shutdownHandler = handler;
    }

    /**
     * Selects the interface address a server listens on. The rule is the same for every role: only
     * this computer, unless the user opens the server to the network.
     *
     * @param openToNetwork whether other computers may connect
     * @param port requested listening port
     * @return a wildcard address if the server is open to the network, otherwise loopback
     */
    public static InetSocketAddress socketAddress(boolean openToNetwork, int port) {
        return openToNetwork
                ? new InetSocketAddress(port)
                : new InetSocketAddress(InetAddress.getLoopbackAddress(), port);
    }

    /**
     * Takes the lock that lets only one server run for the user, since a server owns its port and
     * the host token file. If another server runs, it says so and exits the program.
     *
     * @param advice what the user may do instead, appended to the message
     * @return the lock, which is held until it is closed
     */
    public static InstanceLock acquireServerLock(String advice) {
        try {
            Optional<InstanceLock> lock = InstanceLock.tryAcquire(UserDataFolder.SERVER_LOCK_FILE);
            if (lock.isPresent()) {
                return lock.get();
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not check for a running server.", e);
        }
        String message = "Another FreeRails server of this user is already running. " + advice;
        Logger.tag("Server").error(message);
        System.err.println(message);
        System.exit(1);
        throw new IllegalStateException(message);
    }

    /**
     * Starts a server with a new host token and lets it listen on the requested port, replacing a
     * server started before. This may block.
     *
     * @param port the requested listening port, or zero to choose an available port
     * @param openToNetwork whether other computers may connect
     * @return the port actually bound and the host token
     * @throws IOException if the server cannot bind its listening socket
     */
    public synchronized Started start(int port, boolean openToNetwork) throws IOException {
        stop();
        String token = HostTokenFile.generate();
        GameServer server = new GameServer(scenarios, saveGames, new StandardSimulation(), token);
        server.setShutdownHandler(shutdownHandler);
        ServerHost newHost = new ServerHost(server);
        newHost.startUpdates();
        try {
            int bound = newHost.listen(socketAddress(openToNetwork, port));
            host = newHost;
            publishToken(bound, token);
            return new Started(bound, token);
        } catch (IOException | RuntimeException e) {
            newHost.close();
            host = null;
            throw e;
        }
    }

    /**
     * Stops the server from listening and removes its host token file.
     */
    public synchronized void stop() {
        if (host != null) {
            host.close();
            host = null;
        }
        removeTokenFile();
    }

    /**
     * Writes the token file for other processes. A file that cannot be written is not fatal,
     * because the owner of the runner gets the token directly.
     *
     * @param port the port the server listens on
     * @param token the token
     */
    private void publishToken(int port, String token) {
        try {
            HostTokenFile.write(tokenFolder, port, token);
            tokenPort = port;
        } catch (IOException e) {
            Logger.tag("Server").warn(e, "Could not write the host token file.");
        }
    }

    /** Removes the token file of the server that ran last. */
    private void removeTokenFile() {
        if (tokenPort >= 0) {
            HostTokenFile.delete(tokenFolder, tokenPort);
            tokenPort = -1;
        }
    }
}
