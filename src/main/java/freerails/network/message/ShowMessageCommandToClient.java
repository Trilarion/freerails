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
 * Tells one player something the server decided without the player's direct request, for
 * example that ordered trains could not be built, or why a command of the player failed. The
 * message changes nothing in the world.
 *
 * @param message the text to show to the player
 */
public record ShowMessageCommandToClient(String message) implements CommandToClient {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the command.
     *
     * @param message the text to show to the player
     * @throws NullPointerException if the value is null
     */
    public ShowMessageCommandToClient {
        Objects.requireNonNull(message, "message");
    }
}
