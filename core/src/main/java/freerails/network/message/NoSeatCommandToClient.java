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
 * Tells a user that the server runs a game in which they have no seat, so they get neither its
 * world nor its moves. A client that shows an earlier game drops it.
 *
 * @param message the text to show to the user
 */
public record NoSeatCommandToClient(String message) implements CommandToClient {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the command.
     *
     * @param message the text to show to the user
     * @throws NullPointerException if the value is null
     */
    public NoSeatCommandToClient {
        Objects.requireNonNull(message, "message");
    }
}
