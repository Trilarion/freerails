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
 * Claims a seat of the saved game the host prepared: the sender will play that player when the
 * game is loaded. A user holds at most one seat, so a claim gives up the seat claimed before.
 *
 * @param playerName the name of the player in the saved game
 */
public record ClaimSeatCommandToServer(String playerName) implements CommandToServer {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the command.
     *
     * @param playerName the name of the player in the saved game
     * @throws NullPointerException if the value is null
     */
    public ClaimSeatCommandToServer {
        Objects.requireNonNull(playerName, "playerName");
    }
}
