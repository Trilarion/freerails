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

package freerails.network;

import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

/**
 * The first message a client sends after it connected: the player who wants to log on and the
 * password. The server answers with a {@link LogOnResponse}.
 *
 * @param username the player's name
 * @param password the player's password
 */
public record LogOnRequest(String username, String password) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a log-on request.
     *
     * @param username the player's name
     * @param password the player's password
     * @throws NullPointerException if either value is null
     */
    public LogOnRequest {
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(password, "password");
    }

    /**
     * Returns the username without including the password.
     *
     * @return the username
     */
    @Override
    public @NotNull String toString() {
        return username;
    }
}
