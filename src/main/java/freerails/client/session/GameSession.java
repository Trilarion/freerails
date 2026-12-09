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

/*
 *
 */
package freerails.client.session;

import freerails.network.message.CommandToServer;

/**
 * Gives the services access to a game: the world, the local player, move execution and
 * commands to the server. {@link ClientSession} implements it; the world and the player are
 * {@code null} until the server sent the first world.
 */
public interface GameSession extends MoveExecutor {

    /**
     * Sends a command to the server.
     *
     * @param message the command
     */
    void sendCommand(CommandToServer message);

    /**
     * Returns whether the local user is the server's host, who alone may change the game speed.
     *
     * @return whether the server said so when the user logged on
     */
    boolean isHost();

}