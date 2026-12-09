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

 * The first message a client sends after it connected: the player who wants to log on, the
 * password, and optionally the host token, which makes the user the server's host. The server
 * answers with a {@link LogOnResponse}.
 *
 * @param username the player's name
 * @param password the player's password
 * @param hostToken the server's host token, or {@code null} for an ordinary user
 */
public record LogOnRequest(String username, String password, String hostToken) implements Serializable {

    @Serial
    private static final long serialVersionUID = 2L;

    /**
     * Creates a log-on request.
     *
     * @param username the player's name
     * @param password the player's password
     * @param hostToken the server's host token, or {@code null} for an ordinary user
     * @throws NullPointerException if the username or password is null
     */
    public LogOnRequest {
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(password, "password");
    }

    /**
     * Creates the log-on request of an ordinary user.
     *
     * @param username the player's name
     * @param password the player's password
     * @throws NullPointerException if either value is null
     */
    public LogOnRequest(String username, String password) {
        this(username, password, null);
    }

    /**
     * Returns the username without including the password or the host token, so that neither
     * reaches a log.
     *
     * @return the username
     */
    @Override
    public @NotNull String toString() {
        return username;
    }
}
