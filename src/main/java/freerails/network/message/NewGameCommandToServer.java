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
import java.util.Objects;

/**
 * Asks the server to start a new game from a scenario, with a player for each user who joined the
 * game, and some more open seats that latecomers can take. Only the host may.
 *
 * @param scenarioName scenario name understood by the server
 * @param extraSeats the number of open seats besides those of the users who joined
 */
public record NewGameCommandToServer(String scenarioName, int extraSeats) implements CommandToServer {

    @Serial
    private static final long serialVersionUID = 2L;

    /**
     * Creates the command.
     *
     * @param scenarioName scenario name understood by the server
     * @param extraSeats the number of open seats besides those of the users who joined
     * @throws NullPointerException if the name is null
     * @throws IllegalArgumentException if the number is negative
     */
    public NewGameCommandToServer {
        Objects.requireNonNull(scenarioName, "scenarioName");
        if (extraSeats < 0) {
            throw new IllegalArgumentException("The number of extra seats cannot be negative.");
        }
    }

    /**
     * Creates the command for a game without extra seats.
     *
     * @param scenarioName scenario name understood by the server
     * @throws NullPointerException if the value is null
     */
    public NewGameCommandToServer(String scenarioName) {
        this(scenarioName, 0);
    }
}
