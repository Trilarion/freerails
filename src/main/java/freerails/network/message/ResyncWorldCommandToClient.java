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

import freerails.model.world.World;

import java.io.Serial;
import java.util.Objects;

/**
 * Sent from the server to one client in answer to its {@link RequestWorldCommandToServer}: the
 * server's world of the game in progress, which replaces the client's own. Unlike
 * {@link SetWorldCommandToClient}, the world belongs to the game the client already shows, so the
 * client can keep its views.
 *
 * <p>No defensive copy of the world is made: messages reach clients only
 * through a socket {@link freerails.util.net.Connection}, which serializes the
 * world while the server holds its lock. The client therefore always receives
 * its own independent copy of the world.
 *
 * @param world the server's world
 * @param playerId the id of the receiver's player in the world
 */
public record ResyncWorldCommandToClient(World world, int playerId) implements CommandToClient {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the command.
     *
     * @param world the server's world
     * @param playerId the id of the receiver's player in the world
     * @throws NullPointerException if the world is null
     */
    public ResyncWorldCommandToClient {
        Objects.requireNonNull(world, "world");
        if (playerId < 0) {
            throw new IllegalArgumentException("The player id must not be negative.");
        }
    }
}
