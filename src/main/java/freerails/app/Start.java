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

import freerails.network.ConnectionToClient;
import freerails.client.ClientConstants;
import freerails.client.Settings;
import freerails.client.launcher.GameCatalog;
import freerails.client.launcher.JavaFxLauncher;
import freerails.client.launcher.LauncherServices;
import freerails.io.savegame.FullSaveGameManager;
import freerails.io.scenario.ClasspathScenarioSource;
import freerails.util.net.ServerSocketAcceptor;
import freerails.server.FreerailsGameServer;
import freerails.server.FullServerGameModel;
import freerails.server.persistence.SaveGamesManager;
import freerails.server.persistence.ScenarioSource;
import org.tinylog.Logger;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Consumer;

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
        // Prepare the user's settings before starting the selected services.
        Settings.createUserFolder();
        System.setProperty("tinylog.writerFile.file", Settings.LOG_FILE.getAbsolutePath());
        Settings.load();
        ScenarioSource scenarios = new ClasspathScenarioSource();
        SaveGamesManager saveGames = new FullSaveGameManager(
                Settings.SAVE_GAME_FOLDER, Version.VERSION + " (" + Version.GIT_REVISION + ")");
        GameCatalog catalog = new LocalGameCatalog(scenarios, saveGames);
        LauncherServices services = null;
        if (role != Role.CLIENT) {
            try {
                services = new LocalServerServices(role, scenarios, saveGames);
            } catch (IOException e) {
                throw new IllegalStateException("Could not start the local server.", e);
            }
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (role != Role.CLIENT) {
                Logger.tag("Start").info("Server stopped.");
            }
            if (role != Role.SERVER) {
                Logger.tag("Start").info("Client stopped.");
            }
        }, "FreeRails shutdown logger"));

        LauncherServices finalServices = services;
        Integer forcedMode = switch (role) {
            case BOTH -> null;
            case CLIENT -> ClientConstants.MODE_JOIN_NETWORK_GAME;
            case SERVER -> ClientConstants.MODE_SERVER_ONLY;
        };
        boolean allowServerOnly = role == Role.SERVER;
        JavaFxLauncher.launch(
                finalServices,
                catalog,
                forcedMode,
                allowServerOnly,
                () -> {
                    if (role != Role.SERVER) {
                        Logger.tag("Start").info("Client started.");
                    }
                    Settings.save();
                },
                Settings::save);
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
     * Selects the interface address used by the local server for the application role.
     *
     * @param role application role
     * @param port requested listening port
     * @return loopback for local-host games, or a wildcard address for server-only games
     */
    static InetSocketAddress serverSocketAddress(Role role, int port) {
        return role == Role.SERVER
                ? new InetSocketAddress(port)
                : new InetSocketAddress(InetAddress.getLoopbackAddress(), port);
    }

    /**
     * Lists the scenarios and saved games on this computer for the launcher.
     *
     * @param scenarios the scenario source
     * @param saveGames the saved-game store
     */
    private record LocalGameCatalog(ScenarioSource scenarios, SaveGamesManager saveGames)
            implements GameCatalog {

        /**
         * Returns the names of the available scenarios.
         *
         * @return scenario names
         */
        @Override
        public String[] getScenarioNames() {
            return scenarios.getAvailableScenarioNames();
        }

        /**
         * Returns the names of the available saved games.
         *
         * @return saved-game names
         */
        @Override
        public String[] getSaveGameNames() {
            return saveGames.getSaveGameNames();
        }
    }

    /** Provides the local server operations used by the launcher. */
    private static final class LocalServerServices implements LauncherServices {

        private final Role role;
        private final FreerailsGameServer server;
        private final CopyOnWriteArrayList<Consumer<String[]>> playerListeners = new CopyOnWriteArrayList<>();
        private final BlockingQueue<Socket> sockets = new LinkedBlockingQueue<>();
        private ServerSocketAcceptor acceptor;
        private int listeningPort = -1;

        /**
         * Creates the local server and starts its update, connection, and acceptor threads.
         *
         * @param role the application role
         * @param scenarios the scenario source used by the server
         * @param saveGames the saved-game store used by the server
         * @throws IOException if the local server cannot bind its listening socket
         */
        private LocalServerServices(Role role, ScenarioSource scenarios, SaveGamesManager saveGames)
                throws IOException {
            this.role = Objects.requireNonNull(role, "role");
            server = new FreerailsGameServer(scenarios, saveGames);
            server.setServerGameModel(new FullServerGameModel());
            server.addPropertyChangeListener(event -> notifyPlayerListeners());
            startServerUpdates();
            startConnectionDispatcher();
            startHosting(Settings.port);
        }

        /** Runs server updates at the configured interval on a daemon thread. */
        private void startServerUpdates() {
            Thread serverThread = new Thread(() -> {
                while (!Thread.currentThread().isInterrupted()) {
                    long startTime = System.currentTimeMillis();
                    server.update();
                    long elapsed = System.currentTimeMillis() - startTime;
                    if (elapsed < ClientConstants.SERVERUPDATE) {
                        try {
                            Thread.sleep(ClientConstants.SERVERUPDATE - elapsed);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    }
                }
            }, "FreerailsGameServer");
            serverThread.setDaemon(true);
            serverThread.start();
        }

        /**
         * Dispatches accepted sockets to the game server on a daemon thread. Each socket gets its
         * own virtual thread, so a client that is slow to log on does not keep others from joining.
         */
        private void startConnectionDispatcher() {
            Thread connectionThread = new Thread(() -> {
                while (!Thread.currentThread().isInterrupted()) {
                    try {
                        Socket socket = sockets.take();
                        Thread.ofVirtual().name("Client Log-on").start(() -> addConnection(socket));
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            }, "Server Connection Dispatcher");
            connectionThread.setDaemon(true);
            connectionThread.start();
        }

        /**
         * Hands an accepted socket to the game server, which logs the client on.
         *
         * @param socket the accepted socket
         */
        private void addConnection(Socket socket) {
            try {
                server.addConnection(ConnectionToClient.accept(socket));
            } catch (IOException e) {
                Logger.tag("Start").warn(e, "Could not establish an accepted client connection.");
            } catch (RuntimeException e) {
                Logger.tag("Start").error(e, "Could not add an accepted client connection.");
            }
        }

        /**
         * Starts or reuses the local server socket on the requested port.
         *
         * @param port the requested listening port, or zero to choose an available port
         * @return the port actually bound
         * @throws IOException if the server socket cannot be opened
         */
        @Override
        public synchronized int startHosting(int port) throws IOException {
            if (acceptor != null && listeningPort == port && acceptor.isOpen()) {
                return acceptor.getLocalPort();
            }
            if (acceptor != null) {
                acceptor.close();
            }
            acceptor = new ServerSocketAcceptor(serverSocketAddress(role, port), sockets);
            listeningPort = port;
            int actualPort = acceptor.getLocalPort();
            Logger.tag("Start").info("Server started on port " + actualPort + ".");
            return actualPort;
        }

        /**
         * Loads a saved game and refreshes connected-player listeners.
         *
         * @param saveGameName the saved game to load
         * @throws IOException if the saved game cannot be loaded
         */
        @Override
        public void loadGame(String saveGameName) throws IOException {
            server.loadGame(saveGameName);
            notifyPlayerListeners();
        }

        /**
         * Starts a scenario on the local server and refreshes connected-player listeners.
         *
         * @param scenarioName the scenario to start
         */
        @Override
        public void startServerGame(String scenarioName) {
            server.newGame(scenarioName);
            notifyPlayerListeners();
        }

        /**
         * Returns the names of players currently connected to the local server.
         *
         * @return connected player names
         */
        @Override
        public String[] getPlayerNames() {
            return server.getConnectedPlayerNames();
        }

        /**
         * Registers a listener and immediately supplies the current player names.
         *
         * @param listener receives connected-player updates
         */
        @Override
        public void addConnectedPlayersListener(Consumer<String[]> listener) {
            playerListeners.add(Objects.requireNonNull(listener, "listener"));
            listener.accept(getPlayerNames());
        }

        /** Sends the current player names to registered listeners on the calling thread. */
        private void notifyPlayerListeners() {
            String[] playerNames = getPlayerNames();
            for (Consumer<String[]> listener : playerListeners) {
                listener.accept(playerNames);
            }
        }
    }
}
