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

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

/**
 * The server's answer to a log-on request. A successful log-on enters the server's lobby; it does
 * not give the user a player: the server sends the user's player id with each world.
 *
 * @param success whether the user is logged on
 * @param host whether the user is the host, who alone may start, load, and save games
 * @param message why the log-on failed, or {@code null} if it succeeded
 */
public record LogOnResponse(boolean success, boolean host, String message) implements Serializable {

    @Serial
    private static final long serialVersionUID = 2L;

    /**
     * Validates the consistency of the result.
     *
     * @param success whether the user is logged on
     * @param host whether the user is the host
     * @param message why the log-on failed, or {@code null} if it succeeded
     * @throws IllegalArgumentException if a success has a message, or a failure has none or is
     *                                  for the host
     */
    public LogOnResponse {
        if (success && message != null) {
            throw new IllegalArgumentException("A successful login response cannot include a failure message.");
        }
        if (!success && (message == null || host)) {
            throw new IllegalArgumentException("A failed login response must include a failure message.");
        }
    }

    /**
     * Creates a successful response.
     *
     * @param host whether the user is the host
     * @return a successful login response
     */
    public static LogOnResponse success(boolean host) {
        return new LogOnResponse(true, host, null);
    }

    /**
     * Creates a failed response with a message.
     *
     * @param message failure message
     * @return a failed login response
     */
    public static LogOnResponse failure(String message) {
        return new LogOnResponse(false, false, Objects.requireNonNull(message, "message"));
    }
}
