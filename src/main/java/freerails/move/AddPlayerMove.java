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

package freerails.move;

import freerails.model.economy.*;
import freerails.model.economy.transaction.Transaction;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.model.player.Player;
import freerails.model.economy.transaction.BondItemTransaction;
import freerails.model.economy.transaction.ItemTransaction;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;

/**
 * Adds a player to the world.
 */
public class AddPlayerMove implements Move {

    @Serial
    private static final long serialVersionUID = 1L;
    private final Player player;

    /**
     * Creates an add player move from the supplied values.
     *
     * @param player the player
     */
    public AddPlayerMove(@NotNull Player player) {
        this.player = player;
    }

    /**
     * Returns whether this object is equal to the specified object.
     *
     * @param o the object to compare with this object
     * @return true if this object is equal to the specified object, otherwise false
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AddPlayerMove addPlayerMove)) return false;

        return player.equals(addPlayerMove.player)
                && Objects.equals(player.getName(), addPlayerMove.player.getName());
    }

    /**
     * Returns a hash code for this object.
     *
     * @return the hash code for this object
     */
    @Override
    public int hashCode() {
        return Objects.hash(player, player.getName());
    }

    /**
     * Checks whether this move can be applied to the supplied world.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public Status applicable(@NotNull UnmodifiableWorld world) {
        if (isAlreadyASimilarPlayer(world, player))
            return Status.fail("There is already a player with the same name.");

        return Status.OK;
    }

    /**
     * Applies this move to the supplied world.
     *
     * @param world the world whose state is used or updated
     */
    @Override
    public void apply(@NotNull World world) {
        Status status = applicable(world);
        if (!status.isSuccess()) throw new RuntimeException(status.getMessage());
        int playerId = world.addPlayer(player);
        // Sell the player 2 $500,000 bonds at 5% interest.
        world.addTransaction(player, BondItemTransaction.issueBond(5, world.getClock().getCurrentTime()));
        // Issue stock
        Money initialStockPrice = new Money(5);
        Transaction transaction = ItemTransaction.issueStock(playerId, 100000, initialStockPrice, world.getClock().getCurrentTime());
        world.addTransaction(player, transaction);
    }

    /**
     * Checks whether a player with a case-insensitively matching name is
     * already present in the world.
     *
     * @param world world to search
     * @param playerToAdd player whose name is checked
     * @return {@code true} if a player with the same name exists
     */
    private static boolean isAlreadyASimilarPlayer(UnmodifiableWorld world, Player playerToAdd) {
        for (Player player: world.getPlayers()) {
            if (player.getName().equalsIgnoreCase(playerToAdd.getName())) {
                return true;
            }
        }
        return false;
    }
}
