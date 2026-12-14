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

package freerails.client.service.host;

import java.util.Objects;

/**
 * A server that another process of the same user runs on this computer, which the launcher offers
 * to join.
 *
 * @param port the port the server listens on
 * @param hostToken the secret that makes a user the server's host
 * @param insideApplication whether the server runs inside another FreeRails window, whose user is
 *                          its host, and not as a headless server, which needs one
 */
public record RunningServer(int port, String hostToken, boolean insideApplication) {

    /**
     * Creates the description of a server.
     *
     * @throws NullPointerException if {@code hostToken} is null
     */
    public RunningServer {
        Objects.requireNonNull(hostToken, "hostToken");
    }

    /**
     * Leaves out the token, so that it does not reach a log.
     *
     * @return the text
     */
    @Override
    public String toString() {
        return "RunningServer[port=" + port + ", insideApplication=" + insideApplication + ']';
    }
}
