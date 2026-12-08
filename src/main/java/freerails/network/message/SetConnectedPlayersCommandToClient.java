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

package freerails.network.message;

import java.io.Serial;
import java.util.List;

/**
 * Tells a client who is logged on to the server, in the order they logged on, and who is the
 * host, who alone may start, load, and save games.
 *
 * @param playerNames the names of the logged-on users, in the order they logged on
 * @param host the name of the host, or {@code null} if the server has no host or the host is not
 *             logged on
 */
public record SetConnectedPlayersCommandToClient(List<String> playerNames, String host) implements CommandToClient {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a command with an unmodifiable copy of the list.
     *
     * @param playerNames the names of the logged-on users, in the order they logged on
     * @param host the name of the host, or {@code null}
     * @throws NullPointerException if the list or one of its names is null
     */
    public SetConnectedPlayersCommandToClient {
        playerNames = List.copyOf(playerNames);
    }
}

