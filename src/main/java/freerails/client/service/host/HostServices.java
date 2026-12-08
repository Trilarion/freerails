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

package freerails.client.service.host;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * The operations of a locally hosted server, which the launcher uses without knowing server types.
 * A hosted game needs only {@link #startHosting}: the host's client then starts games through the
 * protocol. The other operations are for the server-only role, which has no client. The
 * operations may block, so they run away from the calling thread and return futures, which
 * complete on another thread.
 */
public interface HostServices {

    /**
     * Starts listening for clients on the selected port.
     *
     * @param port the port to listen on
     * @param hostName the name of the user who may start, load, and save games through the
     *                 protocol, or {@code null} for none, as in the server-only role
     * @return the port actually bound, which may differ when {@code port} is zero; fails with an
     *         {@link java.io.IOException} if the server cannot listen on the port
     */
    CompletableFuture<Integer> startHosting(int port, String hostName);

    /**
     * Returns the scenarios and saved games of the local server.
     *
     * @return the lists
     */
    CompletableFuture<GameLists> gameLists();

    /**
     * Loads a saved game into the local server. Logged-on players take the seats of their names.
     *
     * @param saveGameName the saved game to load
     * @return completes when the game is loaded; fails with an {@link java.io.IOException} if it
     *         cannot be loaded
     */
    CompletableFuture<Void> loadGame(String saveGameName);

    /**
     * Starts a scenario on the local server, with a player for each logged-on user.
     *
     * @param scenarioName the scenario to start
     * @return completes when the game is started
     */
    CompletableFuture<Void> startServerGame(String scenarioName);

    /**
     * Registers for connected-player updates.
     *
     * @param listener receives the names of the logged-on users after each update; it may be
     *                 called on any thread, so a listener that updates the UI must move to the UI
     *                 thread itself
     */
    void addConnectedPlayersListener(Consumer<List<String>> listener);

    /**
     * The scenarios and saved games of a server.
     *
     * @param scenarios the scenario names
     * @param savedGames the saved-game names
     */
    record GameLists(List<String> scenarios, List<String> savedGames) {

        /**
         * Keeps unmodifiable copies of the lists.
         *
         * @param scenarios the scenario names
         * @param savedGames the saved-game names
         */
        public GameLists {
            scenarios = List.copyOf(scenarios);
            savedGames = List.copyOf(savedGames);
        }
    }
}
