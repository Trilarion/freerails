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

package freerails.network.command;

import freerails.model.world.World;

import java.util.List;

/**
 * The client as a {@link CommandToClient} sees it: the methods the server can call on a client
 * through a command.
 *
 * @see CommandToClient
 */
public interface ClientCommandTarget {

    /**
     * Replaces the client's world after a new game starts or is loaded, or when the client joins
     * a game in progress.
     *
     * @param world game world to install
     */
    void setWorld(World world);

    /**
     * Replaces the client's world with the server's world of the same game, which the client
     * asked for because its own may differ. By default this is the same as
     * {@link #setWorld(World)}.
     *
     * @param world the server's world
     */
    default void resyncWorld(World world) {
        setWorld(world);
    }

    /**
     * Receives the scenarios and saved games available on the server. By default the lists are
     * ignored.
     *
     * @param scenarioNames the names of the scenarios available on the server
     * @param savedGameNames the names of the saved games available on the server
     */
    default void setGameLists(List<String> scenarioNames, List<String> savedGameNames) {}

    /**
     * Receives the names of the players logged on to the server. By default the list is ignored.
     *
     * @param playerNames the names of the logged-on players, ordered by player id
     */
    default void setConnectedPlayers(List<String> playerNames) {}

    /**
     * Shows a message from the server to the player, such as that ordered trains could not be
     * built. By default the message is not shown; clients with a user interface override this.
     *
     * @param message the text to show
     */
    default void showMessage(String message) {}

}