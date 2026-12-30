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
 * The first message a client sends after it connected: the name of the user who wants to log on,
 * the token that proves who they are, and optionally the host token, which makes the user the
 * server's host. The server answers with a {@link LogOnResponse}.
 *
 * <p>A user who has no token yet logs on without one and gets one in the answer; the client keeps
 * it for this server and presents it at every later log-on, also after losing the connection, to
 * be the same user again. The name only labels the user: it is used when a new user is created,
 * and the name the server already knows is kept for a user who presents a known token.
 *
 * @param username the name the user asks for
 * @param token the token the server gave this user, or {@code null} for a new user
 * @param hostToken the server's host token, or {@code null} for an ordinary user
 * @param protocolVersion the client's {@link NetworkLimits#PROTOCOL_VERSION}; 0 if the client is from
 *                        before there was one, as a missing field is read as 0
 */
public record LogOnRequest(String username, String token, String hostToken, int protocolVersion)
        implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a log-on request.
     *
     * @param username the name the user asks for
     * @param token the token the server gave this user, or {@code null} for a new user
     * @param hostToken the server's host token, or {@code null} for an ordinary user
     * @param protocolVersion the client's version of the protocol
     * @throws NullPointerException if the username is null
     */
    public LogOnRequest {
        Objects.requireNonNull(username, "username");
    }

    /**
     * Creates a log-on request of this version of the protocol.
     *
     * @param username the name the user asks for
     * @param token the token the server gave this user, or {@code null} for a new user
     * @param hostToken the server's host token, or {@code null} for an ordinary user
     * @throws NullPointerException if the username is null
     */
    public LogOnRequest(String username, String token, String hostToken) {
        this(username, token, hostToken, NetworkLimits.PROTOCOL_VERSION);
    }

    /**
     * Creates the log-on request of a new, ordinary user.
     *
     * @param username the name the user asks for
     * @throws NullPointerException if the name is null
     */
    public LogOnRequest(String username) {
        this(username, null, null);
    }

    /**
     * Creates the log-on request of an ordinary user.
     *
     * @param username the name the user asks for
     * @param token the token the server gave this user, or {@code null} for a new user
     * @throws NullPointerException if the name is null
     */
    public LogOnRequest(String username, String token) {
        this(username, token, null);
    }

    /**
     * Returns the username without including the tokens, so that neither reaches a log.
     *
     * @return the username
     */
    @Override
    public @NotNull String toString() {
        return username;
    }
}
