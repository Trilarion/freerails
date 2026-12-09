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

import freerails.client.ClientApplication;
import freerails.client.viewmodel.launcher.LaunchMode;
import freerails.io.savegame.FileSavedGameStore;
import freerails.io.scenario.ClasspathScenarioSource;
import freerails.server.GameServer;
import freerails.server.ServerHost;
import freerails.server.simulation.StandardSimulation;
import freerails.server.storage.SavedGameStore;
import freerails.server.storage.ScenarioSource;
import freerails.client.service.host.LocalServer;
import org.tinylog.Logger;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Composes the desktop client and optional local game server. This is the application's
 * composition root: it alone creates the I/O implementations and hands them to the server
 * and the launcher.
 */
public final class Start {

    /** Selects which application roles are started. */
    enum Role {
        BOTH,
        CLIENT,
        SERVER
    }

    /** Prevents construction of this application entry point. */
    private Start() {}

    /**
     * Starts the selected application roles and displays the JavaFX launcher.
     *
     * @param args command-line role selection
     */
    public static void main(String[] args) {
        Role role = parseRole(args);
        UserDataFolder.create();
        System.setProperty("tinylog.writerFile.file", UserDataFolder.LOG_FILE.toAbsolutePath().toString());
        // Only one server may run for the user: it owns the port and the host token file. Clients
        // are not limited, so a client can join a server on the same computer.
        InstanceLock serverLock = null;
        if (role != Role.CLIENT) {
            serverLock = acquireServerLock();
        }
        ScenarioSource scenarios = new ClasspathScenarioSource();
        SavedGameStore saveGames = new FileSavedGameStore(
                UserDataFolder.FOLDER, Version.VERSION + " (" + Version.GIT_REVISION + ")");
        EmbeddedLocalServer localServer = null;
        if (role != Role.CLIENT) {
            localServer = new EmbeddedLocalServer(scenarios, saveGames, UserDataFolder.FOLDER);
        }
        EmbeddedLocalServer embedded = localServer;
        InstanceLock heldLock = serverLock;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (embedded != null) {
                embedded.stop();
            }
            if (heldLock != null) {
                try {
                    heldLock.close();
                } catch (IOException e) {
                    Logger.tag("Start").warn(e, "Could not release the server lock.");
                }
            }
            if (role != Role.CLIENT) {
                Logger.tag("Start").info("Server stopped.");
            }
            if (role != Role.SERVER) {
                Logger.tag("Start").info("Client stopped.");
            }
        }, "FreeRails shutdown logger"));

        LaunchMode forcedMode = switch (role) {
            case BOTH -> null;
            case CLIENT -> LaunchMode.JOIN_GAME;
            case SERVER -> LaunchMode.SERVER_ONLY;
        };
        ClientApplication.launch(localServer, forcedMode, role == Role.SERVER,
                UserDataFolder.SETTINGS_FILE);
    }

    /**
     * Takes the lock that lets only one server run for the user. If another server runs, the
     * application says so and exits.
     *
     * @return the lock, which is held until the application ends
     */
    private static InstanceLock acquireServerLock() {
        try {
            Optional<InstanceLock> lock = InstanceLock.tryAcquire(UserDataFolder.SERVER_LOCK_FILE);
            if (lock.isPresent()) {
                return lock.get();
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not check for a running server.", e);
        }
        String message = "Another FreeRails server of this user is already running. Close it first, or start "
                + "this one with --client to join it.";
        Logger.tag("Start").error(message);
        System.err.println(message);
        System.exit(1);
        throw new IllegalStateException(message);
    }

    /**
     * Parses the command-line application role.
     *
     * @param args command-line arguments
     * @return the selected application role
     * @throws NullPointerException if {@code args} is null
     * @throws IllegalArgumentException if an argument is unknown or roles conflict
     */
    static Role parseRole(String[] args) {
        Objects.requireNonNull(args, "args");
        Role role = null;
        for (String arg : args) {
            Role requestedRole = switch (arg) {
                case "--both" -> Role.BOTH;
                case "--client" -> Role.CLIENT;
                case "--server" -> Role.SERVER;
                default -> throw new IllegalArgumentException(usage());
            };
            if (role != null) {
                throw new IllegalArgumentException(usage());
            }
            role = requestedRole;
        }
        return role == null ? Role.BOTH : role;
    }

    /** Returns the command-line usage string. */
    private static String usage() {
        return "Usage: freerails [--both|--client|--server]";
    }

    /**
     * Selects the interface address a server listens on. The rule is the same for every role: only
     * this computer, unless the user opens the server to the network.
     *
     * @param openToNetwork whether other computers may connect
     * @param port requested listening port
     * @return a wildcard address if the server is open to the network, otherwise loopback
     */
    static InetSocketAddress serverSocketAddress(boolean openToNetwork, int port) {
        return openToNetwork
                ? new InetSocketAddress(port)
                : new InetSocketAddress(InetAddress.getLoopbackAddress(), port);
    }

    /**
     * Runs a server inside the application. Like any server, it is configured with its host token,
     * the address to listen on, and its scenario and saved-game sources; the application only starts
     * it, on a virtual thread so the caller never waits for it. Everything else goes through
     * clients. The host token is new at every start; it also goes to a file for other processes of
     * the user (see {@link HostTokenFile}).
     */
    private static final class EmbeddedLocalServer implements LocalServer {

        private final ScenarioSource scenarios;
        private final SavedGameStore saveGames;
        private final Path tokenFolder;
        private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        private ServerHost host;
        private int tokenPort = -1;

        /**
         * Creates the local server, which does nothing until it is started.
         *
         * @param scenarios the scenario source used by the server
         * @param saveGames the saved-game store used by the server
         * @param tokenFolder the folder the host token file goes to
         */
        private EmbeddedLocalServer(ScenarioSource scenarios, SavedGameStore saveGames, Path tokenFolder) {
            this.scenarios = Objects.requireNonNull(scenarios, "scenarios");
            this.saveGames = Objects.requireNonNull(saveGames, "saveGames");
            this.tokenFolder = Objects.requireNonNull(tokenFolder, "tokenFolder");
        }

        /**
         * Starts a server with a new host token and lets it listen on the requested port, replacing
         * a server started before.
         *
         * @param port the requested listening port, or zero to choose an available port
         * @param openToNetwork whether other computers may connect
         * @return the port actually bound and the host token
         */
        @Override
        public CompletableFuture<Started> start(int port, boolean openToNetwork) {
            CompletableFuture<Started> result = new CompletableFuture<>();
            executor.execute(() -> {
                try {
                    result.complete(startServer(port, openToNetwork));
                } catch (IOException | RuntimeException | Error exception) {
                    result.completeExceptionally(exception);
                }
            });
            return result;
        }

        /**
         * Stops the server from listening and removes its host token file.
         */
        private synchronized void stop() {
            if (host != null) {
                host.close();
                host = null;
            }
            removeTokenFile();
        }

        /**
         * Creates the server with a new host token, starts its updates, and lets clients connect.
         *
         * @param port the port to listen on
         * @param openToNetwork whether other computers may connect
         * @return the port actually bound and the host token
         * @throws IOException if the server cannot bind its listening socket
         */
        private synchronized Started startServer(int port, boolean openToNetwork) throws IOException {
            stop();
            String token = HostTokenFile.generate();
            ServerHost newHost = new ServerHost(new GameServer(scenarios, saveGames, new StandardSimulation(),
                    token));
            newHost.startUpdates();
            try {
                int bound = newHost.listen(serverSocketAddress(openToNetwork, port));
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
         * Writes the token file for other processes. A file that cannot be written is not fatal,
         * because the application's own client gets the token directly.
         *
         * @param port the port the server listens on
         * @param token the token
         */
        private void publishToken(int port, String token) {
            try {
                HostTokenFile.write(tokenFolder, port, token);
                tokenPort = port;
            } catch (IOException e) {
                Logger.tag("Start").warn(e, "Could not write the host token file.");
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
}
