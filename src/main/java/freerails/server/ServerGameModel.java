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

import freerails.model.world.World;
import freerails.move.MoveReceiver;

/**
 * Defines the server-side game model that holds the authoritative world and advances it.
 */
public interface ServerGameModel {

    /**
     * Advances the model by one server update cycle.
     *
     * @param moveReceiver the receiver to which generated moves are submitted
     * @param messageReceiver the receiver of messages for single players
     */
    void update(MoveReceiver moveReceiver, PlayerMessageReceiver messageReceiver);

    /**
     * Replaces the model's world.
     *
     * @param world the game world used by this operation
     */
    void setWorld(World world);

    /**
     * Returns the world maintained by this server model.
     *
     * @return the current game world
     */
    World getWorld();

}
