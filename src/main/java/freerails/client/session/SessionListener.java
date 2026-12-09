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

package freerails.client.session;

import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.network.message.SetSeatsCommandToClient.Phase;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import freerails.network.message.SetServerStatsCommandToClient.Stats;

import java.io.IOException;
import java.util.List;

/**
 * Hears what happens to a {@link ClientSession}. Every method does nothing by default, so a
 * listener overrides only what it needs. Listeners subscribe with
 * {@link ClientSession#subscribe(SessionListener, java.util.concurrent.Executor)} and are called on
 * the executor they gave.
 */
public interface SessionListener {

    /**
     * Called when a world from the server was installed.
     *
     * @param world the session's world, which a later resynchronization replaces in place
     * @param player the local player in that world
     * @param resynchronized {@code true} if the world replaced the previous one in place, so the
     *                       views of the previous world fit it; {@code false} if it is a new game
     *                       whose views must be built anew
     */
    default void worldInstalled(UnmodifiableWorld world, Player player, boolean resynchronized) {}

    /**
     * Called when the server rejects a move this client already applied. The client then asks
     * for the server's world, which takes the move back.
     *
     * @param reason the server's reason
     */
    default void moveRejected(String reason) {}

    /**
     * Called when the server sends a message to the player, such as that ordered trains could not
     * be built.
     *
     * @param message the text to show
     */
    default void serverMessage(String message) {}

    /**
     * Called when the server runs a game in which the player has no seat. The session keeps the
     * world it had, which no longer takes part in the server's game.
     *
     * @param message the text to show
     */
    default void seatLost(String message) {}

    /**
     * Called when the server sends its lists of scenarios and saved games.
     *
     * @param scenarios the scenario names
     * @param savedGames the saved-game names
     */
    default void gameListsChanged(List<String> scenarios, List<String> savedGames) {}

    /**
     * Called when the server sends who is logged on to it.
     *
     * @param playerNames the names of the logged-on users, in the order they logged on
     * @param host the name of the host, or {@code null} if the host is not logged on
     */
    default void connectedPlayersChanged(List<String> playerNames, String host) {}

    /**
     * Called when the server sends the seats it shows: who will play the next new game, the seats
     * of the saved game the host prepared, or those of the running game.
     *
     * @param phase which seats these are
     * @param savedGame the name of the prepared saved game, or {@code null} for the other phases
     * @param seats the seats
     */
    default void seatsChanged(Phase phase, String savedGame, List<Seat> seats) {}

    /**
     * Called when the server tells the user the name it knows them by: after logging on, and after
     * a rename.
     *
     * @param name the name
     */
    default void nameChanged(String name) {}

    /**
     * Called when the server sends its statistics, which only the host asks for.
     *
     * @param stats the statistics
     */
    default void serverStatsChanged(Stats stats) {}

    /**
     * Called once when the connection to the server is lost.
     *
     * @param cause what went wrong
     */
    default void connectionLost(IOException cause) {}
}
