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
 * Makes a seat open again, whoever holds or has reserved it. Only the host may. A kick also bars
 * the user who held the seat from taking it again in this game; a release does not.
 *
 * @param playerName the name of the seat's player
 * @param kick whether the user who held the seat may not take it again
 */
public record ReleaseSeatCommandToServer(String playerName, boolean kick) implements CommandToServer {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the command.
     *
     * @param playerName the name of the seat's player
     * @param kick whether the user who held the seat may not take it again
     * @throws NullPointerException if the name is null
     */
    public ReleaseSeatCommandToServer {
        Objects.requireNonNull(playerName, "playerName");
    }
}
