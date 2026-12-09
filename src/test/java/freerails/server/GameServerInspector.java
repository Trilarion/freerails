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

import freerails.model.world.UnmodifiableWorld;

/**
 * Lets tests in other packages look into a {@link GameServer}, whose inspection methods are
 * package-private.
 */
public final class GameServerInspector {

    private GameServerInspector() {
    }

    /**
     * Returns the number of open client connections of a server.
     *
     * @param server the server
     * @return the number of open connections
     */
    public static int openConnections(GameServer server) {
        return server.getNumberOpenConnections();
    }

    /**
     * Lets a user join a game without a seat choice.
     *
     * @param server the server
     * @param userId the id of the user
     */
    public static void join(GameServer server, int userId) {
        server.joinGame(userId, null);
    }

    /**
     * Returns the world of the game running on a server.
     *
     * @param server the server
     * @return the world, or null before a game has started
     */
    public static UnmodifiableWorld world(GameServer server) {
        return server.getWorld();
    }
}
