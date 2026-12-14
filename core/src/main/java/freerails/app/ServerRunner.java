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
 * updates, lets clients connect, and writes its port and host token to a file for other processes
 * of the user (see {@link RunningServerFile}). Both the desktop application, for the server it embeds, and
 * the headless {@link ServerMain} use it, so a server behaves the same wherever it runs.
 */
public final class ServerRunner implements AutoCloseable {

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
    private final Path folder;
    private final boolean insideApplication;
    private volatile Runnable shutdownHandler;
    private ServerHost host;
    private boolean published;
    private boolean closed;

    /**
     * Creates the runner, which does nothing until it is started.
     *
     * @param scenarios the scenario source used by the server
     * @param saveGames the saved-game store used by the server
     * @param folder the folder the file about the running server goes to
     * @param insideApplication whether the desktop application embeds the server, and not the
     *                          headless one
     */
    public ServerRunner(ScenarioSource scenarios, SavedGameStore saveGames, Path folder,
                        boolean insideApplication) {
        this.scenarios = Objects.requireNonNull(scenarios, "scenarios");
        this.saveGames = Objects.requireNonNull(saveGames, "saveGames");
        this.folder = Objects.requireNonNull(folder, "folder");
        this.insideApplication = insideApplication;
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
     * Takes the lock that lets only one server run for the user. If another process has it, it says
     * so and exits the program.
     *
     * @param advice what the user may do instead, appended to the message
     * @return the lock, which is held until it is closed
     */
    public static InstanceLock acquireServerLock(String advice) {
        Optional<InstanceLock> lock = tryAcquireServerLock();
        if (lock.isPresent()) {
            return lock.get();
        }
        String message = "Another FreeRails server of this user is already running. " + advice;
        Logger.tag("Server").error(message);
        System.err.println(message);
        System.exit(1);
        throw new IllegalStateException(message);
    }

    /**
     * Takes the lock that lets only one server run for the user, since a server owns its port and
     * the file about the running server.
     *
     * @return the lock, which is held until it is closed, or empty if another process has it
     */
    public static Optional<InstanceLock> tryAcquireServerLock() {
        return tryAcquireServerLock(UserDataFolder.SERVER_LOCK_FILE);
    }

    /**
     * Takes the server lock on a file. Whoever gets it knows that no server runs, so it removes the
     * file a crashed server left next to the lock: while the lock is held, that file is current.
     *
     * @param lockFile the lock file
     * @return the lock, or empty if it is taken
     */
    static Optional<InstanceLock> tryAcquireServerLock(Path lockFile) {
        try {
            Optional<InstanceLock> lock = InstanceLock.tryAcquire(lockFile);
            if (lock.isPresent()) {
                RunningServerFile.delete(lockFile.toAbsolutePath().getParent());
            }
            return lock;
        } catch (IOException e) {
            throw new IllegalStateException("Could not check for a running server.", e);
        }
    }

    /**
     * Starts a server with a new host token and lets it listen on the requested port, replacing a
     * server started before. This may block.
     *
     * @param port the requested listening port, or zero to choose an available port
     * @param openToNetwork whether other computers may connect
     * @return the port actually bound and the host token
     * @throws IOException if the server cannot bind its listening socket
     * @throws IllegalStateException if the runner is closed
     */
    public synchronized Started start(int port, boolean openToNetwork) throws IOException {
        if (closed) {
            throw new IllegalStateException("The application is closing, so it starts no server.");
        }
        stop();
        String token = RunningServerFile.generateToken();
        GameServer server = new GameServer(scenarios, saveGames, new StandardSimulation(), token);
        server.setShutdownHandler(shutdownHandler);
        ServerHost newHost = new ServerHost(server);
        newHost.startUpdates();
        try {
            int bound = newHost.listen(socketAddress(openToNetwork, port));
            host = newHost;
            publish(bound, token);
            return new Started(bound, token);
        } catch (IOException | RuntimeException e) {
            newHost.close();
            host = null;
            throw e;
        }
    }

    /**
     * Stops the server for good: no other one can be started, also not by a caller that is waiting
     * to start one.
     */
    @Override
    public synchronized void close() {
        closed = true;
        stop();
    }

    /**
     * Stops the server, which finishes what it is doing and disconnects all clients, and removes the
     * file about it.
     */
    public synchronized void stop() {
        if (host != null) {
            host.close();
            host = null;
        }
        unpublish();
    }

    /**
     * Writes the file about the server for other processes. A file that cannot be written is not fatal,
     * because the owner of the runner gets the token directly.
     *
     * @param port the port the server listens on
     * @param token the token
     */
    private void publish(int port, String token) {
        try {
            RunningServerFile.write(folder, new RunningServerFile.Content(port, token, insideApplication));
            published = true;
        } catch (IOException e) {
            Logger.tag("Server").warn(e, "Could not write the file of the running server.");
        }
    }

    /** Removes the file about the server that ran last. */
    private void unpublish() {
        if (published) {
            RunningServerFile.delete(folder);
            published = false;
        }
    }
}
