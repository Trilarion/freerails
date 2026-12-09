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
 * Asks the server to offer the seats of a saved game: the server reads the game, sends every
 * client its seats with {@link SetSeatsCommandToClient}, and gives the host the first seat. Only
 * the host may send it; {@link LoadGameCommandToServer} then loads the game with the claimed seats.
 *
 * @param name the name of the saved game
 */
public record PrepareLoadGameCommandToServer(String name) implements CommandToServer {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the command.
     *
     * @param name the name of the saved game
     * @throws NullPointerException if the value is null
     */
    public PrepareLoadGameCommandToServer {
        Objects.requireNonNull(name, "name");
    }
}
