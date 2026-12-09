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

package freerails.server.simulation;

import freerails.model.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Receives messages the game simulation has for one player, such as that ordered trains
 * could not be built. The server passes them to that player's client.
 */
@FunctionalInterface
public interface PlayerMessageReceiver {

    /**
     * Passes a message to a player.
     *
     * @param player the player the message is for
     * @param message the text to show to the player
     */
    void send(@NotNull Player player, @NotNull String message);
}
