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

package freerails.client.service.game;

import freerails.client.concurrent.GameExecutor;
import freerails.client.session.GameSession;
import freerails.network.message.ClaimSeatCommandToServer;
import freerails.network.message.LoadGameCommandToServer;
import freerails.network.message.NewGameCommandToServer;
import freerails.network.message.PrepareLoadGameCommandToServer;
import freerails.network.message.RefreshGameListsCommandToServer;
import freerails.network.message.SaveGameCommandToServer;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * The commands a client gives the server about its games and their seats, as opposed to the
 * actions within a game. Each is sent on the game thread.
 */
public final class ServerCommands {

    private final GameSession session;
    private final GameExecutor executor;

    /**
     * Creates the commands of a session.
     *
     * @param session the session
     * @param executor the game thread
     */
    public ServerCommands(GameSession session, GameExecutor executor) {
        this.session = Objects.requireNonNull(session, "session");
        this.executor = Objects.requireNonNull(executor, "executor");
    }

    /**
     * Asks the server to save the game; only the host may.
     *
     * @param name the name of the saved game
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> saveGame(String name) {
        return executor.run(() -> session.sendCommand(new SaveGameCommandToServer(name)));
    }

    /**
     * Asks the server to load a saved game; only the host may.
     *
     * @param name the name of the saved game
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> loadGame(String name) {
        return executor.run(() -> session.sendCommand(new LoadGameCommandToServer(name)));
    }

    /**
     * Asks the server to start a new game; only the host may.
     *
     * @param scenario the scenario of the new game
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> newGame(String scenario) {
        return executor.run(() -> session.sendCommand(new NewGameCommandToServer(scenario)));
    }

    /**
     * Asks the server to offer the seats of a saved game; only the host may.
     *
     * @param name the name of the saved game
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> prepareLoadGame(String name) {
        return executor.run(() -> session.sendCommand(new PrepareLoadGameCommandToServer(name)));
    }

    /**
     * Claims a seat of the saved game the host prepared.
     *
     * @param playerName the name of the player in the saved game
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> claimSeat(String playerName) {
        return executor.run(() -> session.sendCommand(new ClaimSeatCommandToServer(playerName)));
    }

    /**
     * Asks the server for its lists of scenarios and saved games.
     *
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> refreshGameLists() {
        return executor.run(() -> session.sendCommand(new RefreshGameListsCommandToServer()));
    }
}
