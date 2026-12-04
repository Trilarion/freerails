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

import java.io.Serial;
import java.util.List;

/**
 * Tells a client which players are logged on to the server.
 *
 * @param playerNames the names of the logged-on players, ordered by player id
 */
public record SetConnectedPlayersCommandToClient(List<String> playerNames) implements CommandToClient {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a command with an unmodifiable copy of the list.
     *
     * @param playerNames the names of the logged-on players, ordered by player id
     * @throws NullPointerException if the list or one of its names is null
     */
    public SetConnectedPlayersCommandToClient {
        playerNames = List.copyOf(playerNames);
    }

    /**
     * Gives the list to the client.
     *
     * @param client client receiving the list
     */
    @Override
    public void execute(ClientCommandTarget client) {
        client.setConnectedPlayers(playerNames);
    }
}
