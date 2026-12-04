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
 * Tells a client which scenarios it can start and which saved games it can load on the server.
 *
 * @param scenarioNames the names of the scenarios available on the server
 * @param savedGameNames the names of the saved games available on the server
 */
public record SetGameListsCommandToClient(List<String> scenarioNames, List<String> savedGameNames)
        implements CommandToClient {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a command with unmodifiable copies of the lists.
     *
     * @param scenarioNames the names of the scenarios available on the server
     * @param savedGameNames the names of the saved games available on the server
     * @throws NullPointerException if a list or one of its names is null
     */
    public SetGameListsCommandToClient {
        scenarioNames = List.copyOf(scenarioNames);
        savedGameNames = List.copyOf(savedGameNames);
    }

    /**
     * Gives the lists to the client.
     *
     * @param client client receiving the lists
     */
    @Override
    public void execute(ClientCommandTarget client) {
        client.setGameLists(scenarioNames, savedGameNames);
    }
}
