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
import java.util.Objects;

/**
 * Request to start a new game from a scenario.
 *
 * @param scenarioName scenario name understood by the server
 */
public record NewGameCommandToServer(String scenarioName) implements CommandToServer {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a request to start a game from the named scenario.
     *
     * @param scenarioName scenario name understood by the server
     * @throws NullPointerException if the scenario name is null
     */
    public NewGameCommandToServer {
        Objects.requireNonNull(scenarioName, "scenarioName");
    }

    /**
     * Asks the server to create a game from the requested scenario.
     *
     * @param server server that creates the game
     */
    @Override
    public void execute(ServerCommandTarget server) {
        server.newGame(scenarioName);
    }
}
