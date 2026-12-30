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
 * The server's answer to a log-on request. A successful log-on enters the server's lobby; it does
 * not give the user a player: the user joins the game as a second step, and the server then sends
 * the user's player id with each world.
 *
 * @param success whether the user is logged on
 * @param host whether the user is the host, who alone may start, load, and save games
 * @param message why the log-on failed, or {@code null} if it succeeded
 * @param token the token that identifies the user on this server, to present at later log-ons; or
 *              {@code null} if the log-on failed
 * @param protocolVersion the server's {@link NetworkLimits#PROTOCOL_VERSION}; 0 if the server is from
 *                        before there was one, as a missing field is read as 0. Such a server does
 *                        not check the client's version, so the client has to check this one
 */
public record LogOnResponse(boolean success, boolean host, String message, String token, int protocolVersion)
        implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Validates the consistency of the result.
     *
     * @param success whether the user is logged on
     * @param host whether the user is the host
     * @param message why the log-on failed, or {@code null} if it succeeded
     * @param token the user's token, or {@code null} if the log-on failed
     * @param protocolVersion the server's version of the protocol
     * @throws IllegalArgumentException if a success has a message or no token, or a failure has no
     *                                  message or has a token or is for the host
     */
    public LogOnResponse {
        if (success && (message != null || token == null)) {
            throw new IllegalArgumentException("A successful login response has a token and no failure message.");
        }
        if (!success && (message == null || host || token != null)) {
            throw new IllegalArgumentException("A failed login response must include a failure message.");
        }
    }

    /**
     * Creates a successful response.
     *
     * @param host whether the user is the host
     * @param token the user's token
     * @return a successful login response
     */
    public static LogOnResponse success(boolean host, String token) {
        return new LogOnResponse(true, host, null, Objects.requireNonNull(token, "token"),
                NetworkLimits.PROTOCOL_VERSION);
    }

    /**
     * Creates a failed response with a message.
     *
     * @param message failure message
     * @return a failed login response
     */
    public static LogOnResponse failure(String message) {
        return new LogOnResponse(false, false, Objects.requireNonNull(message, "message"), null,
                NetworkLimits.PROTOCOL_VERSION);
    }

    /**
     * Returns a text without the token, so that it does not reach a log.
     *
     * @return the text
     */
    @Override
    public @NotNull String toString() {
        return success ? "LogOnResponse[success, host=" + host + ']' : "LogOnResponse[" + message + ']';
    }
}
