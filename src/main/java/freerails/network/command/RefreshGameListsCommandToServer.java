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

/**
 * Asks the server for its current lists of scenarios and saved games, for example after
 * saved games were added or removed.
 */
public record RefreshGameListsCommandToServer() implements CommandToServer {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Asks the server to send its game lists.
     *
     * @param server server that sends the lists
     */
    @Override
    public void execute(ServerCommandTarget server) {
        server.refreshGameLists();
    }
}
