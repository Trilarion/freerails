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

package freerails.model.scenario;

import freerails.model.economy.transaction.Transaction;
import freerails.model.finance.Broker;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;

/**
 * Adds players to a world, each with the money and bonds a new player starts with.
 */
public final class PlayerSetup {

    private PlayerSetup() {
    }

    /**
     * Returns whether the world already has a player whose name differs from the specified one at
     * most in case.
     *
     * @param world the world to search
     * @param name the name to look for
     * @return true if such a player exists
     */
    public static boolean hasSimilarPlayer(UnmodifiableWorld world, String name) {
        for (Player player : world.getPlayers()) {
            if (player.getName().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Adds a player to the world with the starting transactions of a new player (see
     * {@link Broker#startingTransactions}). The caller checks that the player may be added.
     *
     * @param world the world to add the player to
     * @param player the new player
     */
    public static void addPlayer(World world, Player player) {
        int playerId = world.addPlayer(player);
        for (Transaction transaction : Broker.startingTransactions(playerId, world.getClock().getCurrentTime())) {
            world.addTransaction(player, transaction);
        }
    }
}
