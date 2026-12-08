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
import freerails.client.service.host.GameCatalog;
import freerails.client.settings.SettingsStore;
import freerails.client.viewmodel.launcher.LaunchMode;
import freerails.client.service.host.HostServices;
import freerails.io.savegame.FileSavedGameStore;
import freerails.io.scenario.ClasspathScenarioSource;
import freerails.server.GameServer;
import freerails.server.ServerHost;
import freerails.server.simulation.StandardSimulation;
import freerails.server.storage.SavedGameStore;
import freerails.server.storage.ScenarioSource;
import org.tinylog.Logger;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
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
        UserDataFolder.create();
        System.setProperty("tinylog.writerFile.file", UserDataFolder.LOG_FILE.toAbsolutePath().toString());
        ScenarioSource scenarios = new ClasspathScenarioSource();
        SavedGameStore saveGames = new FileSavedGameStore(
                UserDataFolder.FOLDER, Version.VERSION + " (" + Version.GIT_REVISION + ")");
        GameCatalog catalog = new LocalGameCatalog(scenarios, saveGames);
        HostServices services = null;
        if (role != Role.CLIENT) {
            int port = SettingsStore.load(UserDataFolder.SETTINGS_FILE).serverPort();
            try {
                services = new LocalServerServices(role, scenarios, saveGames, port);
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

        LaunchMode forcedMode = switch (role) {
            case BOTH -> null;
            case CLIENT -> LaunchMode.JOIN_GAME;
            case SERVER -> LaunchMode.SERVER_ONLY;
        };
        ClientApplication.launch(services, catalog, forcedMode, role == Role.SERVER,
                UserDataFolder.SETTINGS_FILE);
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
    private record LocalGameCatalog(ScenarioSource scenarios, SavedGameStore saveGames)
            implements GameCatalog {

        /**
         * Returns the names of the available scenarios.
         *
         * @return scenario names
         */
        @Override
        public String[] getScenarioNames() {
            return scenarios.names().toArray(String[]::new);
        }

        /**
         * Returns the names of the available saved games.
         *
         * @return saved-game names
         */
        @Override
        public String[] getSaveGameNames() {
            return saveGames.names().toArray(String[]::new);
        }
    }

    /**
     * Provides the local server operations used by the launcher. The operations run on virtual
     * threads, so the caller never waits for the server.
     */
    private static final class LocalServerServices implements HostServices {

        private final Role role;
        private final GameServer server;
        private final ServerHost host;
        private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        private final CopyOnWriteArrayList<Consumer<List<String>>> playerListeners = new CopyOnWriteArrayList<>();

        /**
         * Creates the local server, starts its updates, and lets clients connect to it.
         *
         * @param role the application role
         * @param scenarios the scenario source used by the server
         * @param saveGames the saved-game store used by the server
         * @param port the port to listen on, or zero to choose an available port
         * @throws IOException if the local server cannot bind its listening socket
         */
        private LocalServerServices(Role role, ScenarioSource scenarios, SavedGameStore saveGames, int port)
                throws IOException {
            this.role = Objects.requireNonNull(role, "role");
            server = new GameServer(scenarios, saveGames, new StandardSimulation());
            server.addConnectedPlayersListener(names -> notifyPlayerListeners());
            host = new ServerHost(server);
            host.startUpdates();
            host.listen(serverSocketAddress(role, port));
        }

        /**
         * Starts or reuses the local server socket on the requested port.
         *
         * @param port the requested listening port, or zero to choose an available port
         * @return the port actually bound
         */
        @Override
        public CompletableFuture<Integer> startHosting(int port) {
            return call(() -> host.listen(serverSocketAddress(role, port)));
        }

        /**
         * Loads a saved game. The server tells the player listeners if the logged-on players
         * change.
         *
         * @param saveGameName the saved game to load
         * @return completes when the game is loaded
         */
        @Override
        public CompletableFuture<Void> loadGame(String saveGameName) {
            return call(() -> {
                server.loadGame(saveGameName);
                return null;
            });
        }

        /**
         * Starts a scenario on the local server. Starting a game does not change who is logged on.
         *
         * @param scenarioName the scenario to start
         * @return completes when the game is started
         */
        @Override
        public CompletableFuture<Void> startServerGame(String scenarioName) {
            return call(() -> {
                server.newGame(scenarioName);
                return null;
            });
        }

        /**
         * Returns the names of players currently connected to the local server.
         *
         * @return connected player names
         */
        @Override
        public CompletableFuture<List<String>> playerNames() {
            return call(server::getConnectedPlayerNames);
        }

        /**
         * Registers a listener and immediately supplies the current player names.
         *
         * @param listener receives connected-player updates
         */
        @Override
        public void addConnectedPlayersListener(Consumer<List<String>> listener) {
            playerListeners.add(Objects.requireNonNull(listener, "listener"));
            listener.accept(List.copyOf(server.getConnectedPlayerNames()));
        }

        /** Sends the current player names to registered listeners on the calling thread. */
        private void notifyPlayerListeners() {
            List<String> playerNames = List.copyOf(server.getConnectedPlayerNames());
            for (Consumer<List<String>> listener : playerListeners) {
                listener.accept(playerNames);
            }
        }

        /**
         * Runs a task on a virtual thread.
         *
         * @param task the task
         * @param <T> the result type
         * @return the result, completed exceptionally with the exception the task throws
         */
        private <T> CompletableFuture<T> call(Callable<T> task) {
            CompletableFuture<T> result = new CompletableFuture<>();
            executor.execute(() -> {
                try {
                    result.complete(task.call());
                } catch (Exception | Error exception) {
                    result.completeExceptionally(exception);
                }
            });
            return result;
        }
    }
}
