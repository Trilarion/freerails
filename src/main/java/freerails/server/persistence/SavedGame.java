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

package freerails.server.persistence;

import freerails.model.world.World;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * The content of a save-game file: the game world and the accounts of its players.
 *
 * @param world the game world
 * @param accounts the accounts of the players, where the list index is the player id
 */
public record SavedGame(World world, List<PlayerAccount> accounts) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Validates that there is exactly one account per player and that the usernames match the player names.
     */
    public SavedGame {
        Objects.requireNonNull(world, "world");
        accounts = List.copyOf(Objects.requireNonNull(accounts, "accounts"));
        if (accounts.size() != world.getPlayers().size()) {
            throw new IllegalArgumentException("Expected " + world.getPlayers().size()
                    + " accounts but got " + accounts.size());
        }
        for (int i = 0; i < accounts.size(); i++) {
            String playerName = world.getPlayer(i).getName();
            String username = accounts.get(i).username();
            if (!playerName.equals(username)) {
                throw new IllegalArgumentException("Account " + i + " is for " + username
                        + " but the player is " + playerName);
            }
        }
    }
}
