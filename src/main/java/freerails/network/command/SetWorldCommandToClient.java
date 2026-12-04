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

package freerails.network.command;

import freerails.model.world.World;

import java.io.Serial;
import java.util.Objects;

/**
 * Sent from the server to the client when (i) a new game is started, (ii) a
 * game is loaded, or (iii) the client connects to a game in progress.
 *
 * <p>No defensive copy of the world is made: commands reach clients only
 * through a socket {@link freerails.util.net.Connection}, which serializes the
 * world while the server holds its lock and resets the object stream after
 * each message. The client therefore always receives its own independent
 * copy of the world.
 *
 * @param world world to deliver to the client
 */
public record SetWorldCommandToClient(World world) implements CommandToClient {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a command for delivering the supplied world to the client.
     *
     * @param world world to deliver to the client
     * @throws NullPointerException if the world is null
     */
    public SetWorldCommandToClient {
        Objects.requireNonNull(world, "world");
    }

    /**
     * Installs the received world on the client.
     *
     * @param client client receiving the world
     */
    @Override
    public void execute(ClientCommandTarget client) {
        client.setWorld(world);
    }
}
