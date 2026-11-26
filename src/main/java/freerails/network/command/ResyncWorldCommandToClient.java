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

/**
 * Sent from the server to one client in answer to its {@link RequestWorldCommandToServer}: the
 * server's world of the game in progress, which replaces the client's own. Unlike
 * {@link SetWorldCommandToClient}, the world belongs to the game the client already shows, so the
 * client can keep its views. As there, the world reaches the client as its own copy, because
 * commands are serialized on their way.
 *
 * @param world the server's world
 */
public record ResyncWorldCommandToClient(World world) implements CommandToClient {

    /**
     * Replaces the client's world with the server's.
     *
     * @param client client receiving the world
     * @return successful status after the world is installed
     */
    @Override
    public CommandStatus execute(ClientControlInterface client) {
        client.resyncGameModel(world);
        return new CommandStatus(true);
    }
}
