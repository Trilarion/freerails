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
 * The operations may block, so they run away from the calling thread and return futures, which
 * complete on another thread.
 */
public interface HostServices {

    /**
     * Starts listening for clients on the selected port.
     *
     * @param port the port to listen on
     * @return the port actually bound, which may differ when {@code port} is zero; fails with an
     *         {@link java.io.IOException} if the server cannot listen on the port
     */
    CompletableFuture<Integer> startHosting(int port);

    /**
     * Loads a saved game into the local server.
     *
     * @param saveGameName the saved game to load
     * @return completes when the game is loaded; fails with an {@link java.io.IOException} if it
     *         cannot be loaded
     */
    CompletableFuture<Void> loadGame(String saveGameName);

    /**
     * Starts a scenario on the local server.
     *
     * @param scenarioName the scenario to start
     * @return completes when the game is started
     */
    CompletableFuture<Void> startServerGame(String scenarioName);

    /**
     * Returns the names of the players of the local server's game.
     *
     * @return the player names
     */
    CompletableFuture<List<String>> playerNames();

    /**
     * Registers for connected-player updates.
     *
     * @param listener receives the current player names after each update; it may be called on
     *                 any thread, so a listener that updates the UI must move to the UI thread itself
     */
    void addConnectedPlayersListener(Consumer<List<String>> listener);
}
