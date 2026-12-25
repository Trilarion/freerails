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
 * Asks the server to start a new game from a scenario or from the position of a saved game, with a
 * player for each user who joined the game, some more open seats that latecomers can take, and some
 * railroads that the computer controls. Only the host may.
 *
 * @param name the name of the scenario, or of the saved game whose position the game starts from
 * @param extraSeats the number of open seats besides those of the users who joined
 * @param computerRailroads the number of computer-controlled railroads that are added
 */
public record NewGameCommandToServer(String name, int extraSeats, int computerRailroads) implements CommandToServer {

    @Serial
    private static final long serialVersionUID = 1L;

    /** The most computer-controlled railroads that can be added to a new game. */
    public static final int MAX_COMPUTER_RAILROADS = 9;

    /**
     * Creates the command.
     *
     * @param name the name of the scenario, or of the saved game whose position the game starts from
     * @param extraSeats the number of open seats besides those of the users who joined
     * @param computerRailroads the number of computer-controlled railroads that are added
     * @throws NullPointerException if the name is null
     * @throws IllegalArgumentException if a number is out of range
     */
    public NewGameCommandToServer {
        Objects.requireNonNull(name, "name");
        if (extraSeats < 0) {
            throw new IllegalArgumentException("The number of extra seats cannot be negative.");
        }
        if (computerRailroads < 0 || computerRailroads > MAX_COMPUTER_RAILROADS) {
            throw new IllegalArgumentException("The number of computer-controlled railroads must be from 0 to "
                    + MAX_COMPUTER_RAILROADS + '.');
        }
    }

    /**
     * Creates the command for a game to which no computer-controlled railroads are added.
     *
     * @param name the name of the scenario, or of the saved game whose position the game starts from
     * @param extraSeats the number of open seats besides those of the users who joined
     */
    public NewGameCommandToServer(String name, int extraSeats) {
        this(name, extraSeats, 0);
    }

    /**
     * Creates the command for a game without extra seats and computer-controlled railroads.
     *
     * @param name the name of the scenario, or of the saved game whose position the game starts from
     * @throws NullPointerException if the value is null
     */
    public NewGameCommandToServer(String name) {
        this(name, 0, 0);
    }
}
