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
import freerails.network.message.JoinGameCommandToServer;
import freerails.network.message.LeaveGameCommandToServer;
import freerails.network.message.LoadGameCommandToServer;
import freerails.network.message.NewGameCommandToServer;
import freerails.network.message.PrepareLoadGameCommandToServer;
import freerails.network.message.RefreshGameListsCommandToServer;
import freerails.network.message.ReleaseSeatCommandToServer;
import freerails.network.message.RenameCommandToServer;
import freerails.network.message.RequestServerStatsCommandToServer;
import freerails.network.message.ShutdownCommandToServer;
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
     * Asks the server to start a new game; only the host may. The users who joined play it, and
     * open seats are left for latecomers.
     *
     * @param name the scenario, or the saved game whose position the new game starts from
     * @param extraSeats the number of open seats besides those of the users who joined
     * @param computerRailroads the number of computer-controlled railroads that are added
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> newGame(String name, int extraSeats, int computerRailroads) {
        return executor.run(() -> session.sendCommand(
                new NewGameCommandToServer(name, extraSeats, computerRailroads)));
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
     * Joins the game: before a game starts, the user will play the next new game; otherwise the
     * user takes an open seat.
     *
     * @param playerName the name of the seat to take, or {@code null} for the first open seat
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> joinGame(String playerName) {
        return executor.run(() -> session.sendCommand(new JoinGameCommandToServer(playerName)));
    }

    /**
     * Leaves the game and stays logged on; the user's seat becomes open.
     *
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> leaveGame() {
        return executor.run(() -> session.sendCommand(new LeaveGameCommandToServer()));
    }

    /**
     * Changes the user's name, and the name of the player of the user's seat, without logging on
     * again.
     *
     * @param name the new name
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> rename(String name) {
        return executor.run(() -> session.sendCommand(new RenameCommandToServer(name)));
    }

    /**
     * Makes a seat open again, whoever holds or has reserved it; only the host may.
     *
     * @param playerName the name of the seat's player
     * @param kick whether the user who held the seat may not take it again
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> releaseSeat(String playerName, boolean kick) {
        return executor.run(() -> session.sendCommand(new ReleaseSeatCommandToServer(playerName, kick)));
    }

    /**
     * Asks the server for its statistics; only the host may.
     *
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> requestServerStats() {
        return executor.run(() -> session.sendCommand(new RequestServerStatsCommandToServer()));
    }

    /**
     * Asks the server to shut down; only the host may, and only a server that its owner lets
     * clients stop (a headless server does, the one inside the desktop application does not).
     *
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> shutdownServer() {
        return executor.run(() -> session.sendCommand(new ShutdownCommandToServer()));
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
