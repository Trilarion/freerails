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

package freerails.server;

import freerails.network.ConnectionToClient;

/**
 * Defines a server that can accept connections to clients.
 */
public interface GameServer {

    /**
     * Adds a client connection to the server. The client must log on first; until it does, or
     * if it fails to, the server is not held up. The method returns once the log-on is done or
     * has failed.
     *
     * @param connection the client connection to add to the server
     */
    void addConnection(ConnectionToClient connection);

    /**
     * Returns the number of open client connections.
     *
     * @return the number of open connections
     */
    int getNumberOpenConnections();

}